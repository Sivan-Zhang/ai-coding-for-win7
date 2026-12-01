#!/bin/bash
set -Eeuo pipefail
umask 077
service=codewise-account.service
target=/opt/codewise-account/codewise-account-server.jar
base=$(cd -- "$(dirname -- "$0")" && pwd)
[[ $EUID -eq 0 && $# -le 1 ]] || { echo 'Usage: sudo bash apply.sh [server-market-private-key-path]'; exit 1; }
(cd "$base" && sha256sum -c SHA256SUMS)
prop(){ systemctl show "$service" -p "$1" --value; }
env_of(){ tr '\0' '\n' <"/proc/$1/environ" | sed -n "s/^$2=//p"; }
data_path(){
 local pid=$1 value cwd
 value=$(env_of "$pid" CODEWISE_DATA)
 cwd=$(readlink -f "/proc/$pid/cwd")
 value=${value:-./usage-data}
 [[ $value = /* ]] || value="$cwd/$value"
 realpath -e -- "$value"
}
pid=$(prop MainPID)
[[ $pid =~ ^[1-9][0-9]*$ && -f $target ]] || { echo 'Start the existing account service first. No files were changed.'; exit 1; }
grep -Fzxq -- "$target" "/proc/$pid/cmdline" || { echo 'Unsupported service JAR path. No files were changed.'; exit 1; }
data=$(data_path "$pid")
db="$data/accounts.mv.db"
has_open_database(){
 local fd
 for fd in "/proc/$1/fd/"*; do
  [[ "$db" -ef "$fd" ]] && return 0
 done
 return 1
}
[[ -s $db ]] && has_open_database "$pid" || {
 echo "The running service has no open existing account database at $db. No files were changed."
 exit 1
}
java=$(readlink -f "/proc/$pid/exe")
port=$(env_of "$pid" CODEWISE_PORT); port=${port:-12138}
bind=$(env_of "$pid" CODEWISE_BIND); bind=${bind:-127.0.0.1}
case "$bind" in 0.0.0.0) bind=127.0.0.1;; ::) bind='[::1]';; *:*) bind="[$bind]";; esac
[[ $port =~ ^[0-9]+$ && -x $java ]] || exit 1
key=${1:-}
dropin=/etc/systemd/system/codewise-account.service.d/90-codewise-market-key.conf
if [[ -n $key ]]; then
 [[ $key =~ ^/[A-Za-z0-9_./-]+$ && -s $key ]] || { echo 'Specify an existing absolute key path without spaces.'; exit 1; }
 account=$(prop User)
 runuser -u "${account:-root}" -- test -r "$key" || { echo 'The account service cannot read the market key.'; exit 1; }
fi
echo "Upgrading the running account database at $db"
backup=$(mktemp -d /opt/codewise-account/backup-2026112303-XXXXXXXX)
cp -a -- "$target" "$backup/server.jar"
if [[ -f $dropin ]]; then cp -a -- "$dropin" "$backup/market.conf"; fi
changed_key=false
rollback(){
 trap - ERR
 set +e
 systemctl stop "$service"
 cp -a -- "$backup/server.jar" "$target"
 if $changed_key; then
  if [[ -f $backup/market.conf ]]; then cp -a -- "$backup/market.conf" "$dropin"; else rm -f -- "$dropin"; fi
  systemctl daemon-reload
 fi
 systemctl start "$service"
 echo "Upgrade failed. Previous program restored. Backup: $backup" >&2
 exit 1
}
trap rollback ERR
systemctl stop "$service"
cp -a -- "$db" "$backup/accounts.mv.db"
if [[ -n $key ]]; then
 changed_key=true
 install -d -m 755 "$(dirname "$dropin")"
 printf '[Service]\nEnvironment="CODEWISE_MARKET_PRIVATE_KEY=%s"\n' "$key" >"$dropin"
 systemctl daemon-reload
fi
install -m 644 "$base/codewise-account-server.jar" "$target.new"
mv -f -- "$target.new" "$target"
systemctl start "$service"
ready=false
for attempt in {1..20}; do
 new_pid=$(prop MainPID)
 if [[ $new_pid =~ ^[1-9][0-9]*$ ]] &&
    [[ $(data_path "$new_pid" 2>/dev/null) == "$data" ]] &&
    has_open_database "$new_pid" &&
    [[ -z $key || $(env_of "$new_pid" CODEWISE_MARKET_PRIVATE_KEY) == "$key" ]] &&
    "$java" -cp "$target" com.company.aicoding.account.BackendPublishCheck "http://$bind:$port" 2026112303 >/dev/null 2>&1; then
  ready=true
  break
 fi
 sleep 1
done
if ! $ready; then rollback; fi
trap - ERR
echo "Upgrade done. Account data: $db"
echo "Backup: $backup"

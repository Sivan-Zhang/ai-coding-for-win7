#!/bin/sh
set -eu
cd "$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
umask 077
exec java -Djava.awt.headless=true -cp codewise-account-server.jar com.company.aicoding.account.UsageServer

#!/bin/sh
set -eu
cd "$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
if [ -x ./runtime/bin/node ]; then
  exec ./runtime/bin/node ./src/server.mjs
fi
exec node ./src/server.mjs

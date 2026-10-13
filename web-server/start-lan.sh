#!/bin/sh
set -eu
export CODEWISE_HOST=0.0.0.0
exec sh "$(dirname -- "$0")/start.sh"

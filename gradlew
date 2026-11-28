#!/usr/bin/env bash
export GRADLE_USER_HOME="${XDG_CACHE_HOME:-$HOME/.cache}/gradle"
export GRADLE_CMD_LINE_OPTS="$@"
dir=$(dirname "$0")
cd "$dir"
export _JAVA_OPTIONS="${_JAVA_OPTIONS:-}"
exec "$JAVA_HOME/bin/java" -jar "$dir/gradle.jar" "$@"

#!/usr/bin/env bash
set -euo pipefail

cd $(dirname "$0")/../
GRADLE_NDK_FILEPATH=gradle/libs.versions.toml

case $1 in
get-version)
    perl -ne 'print "$1\n" if ( m/module = "io\.bugtracking:bugtracking-native-ndk", version = "([0-9.]+)"/ )' "$GRADLE_NDK_FILEPATH"
    ;;
get-repo)
    echo "https://github.com/getbugtracking/bugtracking-native.git"
    ;;
set-version)
    version=$2

    echo "Setting bugtracking-native-ndk version to '$version'"

    PATTERN='(module = "io\.bugtracking:bugtracking-native-ndk(?:-outproc)?", version = ")[0-9.]+(")'
    perl -pi -e "s/$PATTERN/\${1}$version\${2}/" "$GRADLE_NDK_FILEPATH"
    ;;
*)
    echo "Unknown argument $1"
    exit 1
    ;;
esac

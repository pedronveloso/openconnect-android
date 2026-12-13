#!/bin/sh
# Build the native libraries and wrapper jars in Docker and copy them into app/.
# Works on hosts where "make -C external" cannot run directly (e.g. macOS).
#
# Run "git submodule update --init" first. Objects are kept in the "oc-native"
# volume; "docker volume rm oc-native" forces a clean rebuild.
set -e

cd "$(dirname "$0")/.."

JARS="install-jar-openconnect-wrapper.jar install-jar-stoken-wrapper.jar"

docker build --platform linux/amd64 -t oc-native -f misc/Dockerfile.native misc

docker run --rm --platform linux/amd64 \
	-v "$PWD":/src:ro -v oc-native:/build -e TARGETS="${*:-install-arch-arm64 $JARS}" oc-native sh -ec '
	mkdir -p /build/external /build/app
	cp -a /src/external/. /build/external/
	make -C /build/external $TARGETS NDK="$NDK"
	cd /build/app && tar -cf /build/artifacts.tar \
		libs src/main/jniLibs src/main/assets/raw
'

docker run --rm --platform linux/amd64 -v oc-native:/build oc-native \
	cat /build/artifacts.tar | tar -xf - -C app

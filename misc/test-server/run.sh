#!/bin/sh
# Throwaway OpenConnect server for testing on an emulator.
#
#   ./run.sh         start it; connect the emulator to 10.0.2.2:4443
#   ./run.sh stop    remove the container and image
#
# Login: tester / test-pass (only reachable from this machine). The certificate
# is self-signed, so the app shows its certificate warning.
set -e
cd "$(dirname "$0")"

if [ "$1" = stop ]; then
	docker rm -f oc-testserver
	docker rmi oc-testserver
	exit
fi

docker build -q -t oc-testserver .
docker run -d --name oc-testserver --cap-add NET_ADMIN --device /dev/net/tun \
	-p 127.0.0.1:4443:4443/tcp -p 127.0.0.1:4443:4443/udp oc-testserver

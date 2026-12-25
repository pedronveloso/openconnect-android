FROM debian:trixie
RUN apt-get update && apt-get install -y ocserv openssl iproute2
RUN mkdir -p /etc/oc && printf 'test-pass\ntest-pass\n' | ocpasswd -c /etc/oc/passwd tester
RUN printf '%s\n' 'auth = "plain[passwd=/etc/oc/passwd]"' 'tcp-port = 4443' 'udp-port = 4443' 'run-as-user = nobody' 'run-as-group = daemon' 'socket-file = /run/ocserv-socket' 'server-cert = /etc/oc/cert.pem' 'server-key = /etc/oc/key.pem' 'device = vpns' 'ipv4-network = 192.168.99.0/24' 'route = default' 'max-clients = 4' 'max-same-clients = 4' 'cisco-client-compat = true' 'try-mtu-discovery = false' 'isolate-workers = false' 'cookie-timeout = 300' > /etc/oc/ocserv.conf
# Generate a fresh certificate even when Docker reuses the image.
COPY traffic-http.pl /etc/oc/traffic-http.pl
CMD ["sh", "-ec", "openssl req -x509 -newkey rsa:2048 -nodes -days 3 -subj /CN=10.0.2.2 -addext subjectAltName=IP:10.0.2.2 -keyout /etc/oc/key.pem -out /etc/oc/cert.pem && { perl /etc/oc/traffic-http.pl & exec ocserv -f -d 1 -c /etc/oc/ocserv.conf; }"]

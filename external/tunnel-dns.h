#ifndef TUNNEL_DNS_H
#define TUNNEL_DNS_H

#include <stdint.h>

/* The cheap test made on every packet, so that only DNS reaches the app.
 * Outgoing: a UDP query to port 53, or TCP to port 853 (DNS over TLS).
 * Incoming: a UDP answer from port 53.
 * Fragments and IPv6 extension headers are left alone. */
static int tunnel_dns_candidate(const uint8_t *ip, int len, int outgoing)
{
	int header, protocol, port;
	const uint8_t *ports;

	if (len >= 20 && (ip[0] >> 4) == 4) {
		header = (ip[0] & 15) * 4;
		/* MF or a nonzero fragment offset */
		if (header < 20 || (ip[6] & 0x3f) || ip[7])
			return 0;
		protocol = ip[9];
	} else if (len >= 40 && (ip[0] >> 4) == 6) {
		header = 40;
		protocol = ip[6];
	} else {
		return 0;
	}

	if (len < header + 8)
		return 0;
	ports = ip + header + (outgoing ? 2 : 0);
	port = (ports[0] << 8) | ports[1];

	if (protocol == 17)
		return port == 53;
	return protocol == 6 && outgoing && port == 853;
}

#endif

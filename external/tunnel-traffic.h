#ifndef TUNNEL_TRAFFIC_H
#define TUNNEL_TRAFFIC_H

#include <stdint.h>
#include <stddef.h>
#include <string.h>

#define TRAFFIC_RECORD_SIZE 44
#define TRAFFIC_BATCH_SIZE 64

static unsigned traffic_u16(const uint8_t *p)
{
	return ((unsigned)p[0] << 8) | p[1];
}

/* Big-endian record, shared with TunnelTrafficSession. The address and port
 * pair is always local first. An unparsed packet keeps its length and direction. */
static void traffic_record(uint8_t *record, const uint8_t *ip, unsigned len, int outgoing)
{
	unsigned version, header, end, protocol, address_size;
	const uint8_t *src, *dst, *ports;

	memset(record, 0, TRAFFIC_RECORD_SIZE);
	record[0] = len >> 24;
	record[1] = len >> 16;
	record[2] = len >> 8;
	record[3] = len;
	record[6] = !!outgoing;
	if (!len)
		return;

	version = ip[0] >> 4;
	if (version == 4 && len >= 20) {
		header = (ip[0] & 15) * 4;
		end = traffic_u16(ip + 2);
		/* MF or a nonzero fragment offset. DF does not affect parsing. */
		if (header < 20 || (traffic_u16(ip + 6) & 0x3fff))
			return;
		protocol = ip[9];
		src = ip + 12;
		dst = ip + 16;
		address_size = 4;
	} else if (version == 6 && len >= 40) {
		header = 40;
		end = header + traffic_u16(ip + 4);
		protocol = ip[6];
		src = ip + 8;
		dst = ip + 24;
		address_size = 16;
	} else {
		return;
	}

	if (header > end || end > len)
		return;
	/* Skip hop-by-hop, routing, destination options and AH. Other extensions,
	 * including fragmentation, remain unattributed. */
	while (version == 6 && (protocol == 0 || protocol == 43 ||
			       protocol == 60 || protocol == 51)) {
		unsigned extension;
		if (end - header < 2)
			return;
		extension = protocol == 51 ? (ip[header + 1] + 2) * 4 :
					     (ip[header + 1] + 1) * 8;
		if (extension > end - header)
			return;
		protocol = ip[header];
		header += extension;
	}

	ports = ip + header;
	if (protocol == 6) {
		unsigned tcp_header;
		if (end - header < 20)
			return;
		tcp_header = (ports[12] >> 4) * 4;
		if (tcp_header < 20 || tcp_header > end - header)
			return;
		/* A bare SYN can reuse a tuple from an earlier socket. */
		record[7] = (ports[13] & 0x12) == 0x02;
	} else if (protocol == 17) {
		if (end - header < 8 || traffic_u16(ports + 4) < 8 ||
		    traffic_u16(ports + 4) > end - header)
			return;
	} else {
		return;
	}

	record[4] = version;
	record[5] = protocol;
	memcpy(record + 8, ports + (outgoing ? 0 : 2), 2);
	memcpy(record + 10, ports + (outgoing ? 2 : 0), 2);
	memcpy(record + 12, outgoing ? src : dst, address_size);
	memcpy(record + 28, outgoing ? dst : src, address_size);
}

#endif

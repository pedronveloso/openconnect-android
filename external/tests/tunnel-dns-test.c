#include <assert.h>
#include <string.h>

#include "../tunnel-dns.h"

/* An IPv4 or IPv6 packet with the ports of its UDP or TCP header. */
static int packet(uint8_t *p, int version, int protocol, int source, int destination)
{
	int header = version == 4 ? 20 : 40;

	memset(p, 0, 64);
	p[0] = version == 4 ? 0x45 : 0x60;
	p[version == 4 ? 9 : 6] = protocol;
	p[header] = source >> 8;
	p[header + 1] = source & 0xff;
	p[header + 2] = destination >> 8;
	p[header + 3] = destination & 0xff;
	return header + 8;
}

int main(void)
{
	uint8_t p[64];
	int version, len;

	for (version = 4; version <= 6; version += 2) {
		len = packet(p, version, 17, 40000, 53);
		assert(tunnel_dns_candidate(p, len, 1));
		assert(!tunnel_dns_candidate(p, len, 0));
		assert(!tunnel_dns_candidate(p, len - 1, 1));

		len = packet(p, version, 17, 53, 40000);
		assert(tunnel_dns_candidate(p, len, 0));
		assert(!tunnel_dns_candidate(p, len, 1));

		len = packet(p, version, 6, 40000, 853);
		assert(tunnel_dns_candidate(p, len, 1));
		len = packet(p, version, 6, 40000, 53);
		assert(!tunnel_dns_candidate(p, len, 1));
		len = packet(p, version, 17, 40000, 443);
		assert(!tunnel_dns_candidate(p, len, 1));
	}

	/* A later fragment has no ports. */
	len = packet(p, 4, 17, 40000, 53);
	p[7] = 1;
	assert(!tunnel_dns_candidate(p, len, 1));
	/* Don't Fragment is not fragmentation. */
	p[7] = 0;
	p[6] = 0x40;
	assert(tunnel_dns_candidate(p, len, 1));
	assert(!tunnel_dns_candidate(p, 0, 1));
	return 0;
}

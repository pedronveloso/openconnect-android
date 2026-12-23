/* cc -std=c11 -Wall -Wextra -Werror external/tests/tunnel-traffic-test.c -o /tmp/tunnel-traffic-test */
#include "../tunnel-traffic.h"

#include <assert.h>

static void ipv4_tcp(void)
{
	uint8_t ip[40] = {
		[0] = 0x45, [3] = sizeof(ip), [9] = 6,
		[12] = 10, [15] = 2, [16] = 192, [19] = 1,
		[20] = 0xc0, [21] = 0x01, [23] = 443 & 255, [22] = 443 >> 8,
		[32] = 0x50, [33] = 2,
	};
	uint8_t record[TRAFFIC_RECORD_SIZE];
	traffic_record(record, ip, sizeof(ip), 1);
	assert(record[3] == sizeof(ip) && record[4] == 4 && record[5] == 6);
	assert(record[6] == 1 && record[7] == 1);
	assert(traffic_u16(record + 8) == 49153 && traffic_u16(record + 10) == 443);
	assert(!memcmp(record + 12, ip + 12, 4) && !memcmp(record + 28, ip + 16, 4));
	traffic_record(record, ip, sizeof(ip), 0);
	assert(record[6] == 0);
	assert(traffic_u16(record + 8) == 443 && traffic_u16(record + 10) == 49153);
	assert(!memcmp(record + 12, ip + 16, 4) && !memcmp(record + 28, ip + 12, 4));

	ip[6] = 0x20; /* Fragment. */
	traffic_record(record, ip, sizeof(ip), 1);
	assert(record[3] == sizeof(ip) && record[4] == 0 && record[6] == 1);
	ip[6] = 0;
	traffic_record(record, ip, sizeof(ip) - 1, 0);
	assert(record[3] == sizeof(ip) - 1 && record[4] == 0);
	ip[9] = 1; /* ICMP. */
	traffic_record(record, ip, sizeof(ip), 0);
	assert(record[3] == sizeof(ip) && record[4] == 0);
}

static void ipv6_udp_with_extension(void)
{
	uint8_t ip[56] = {
		[0] = 0x60, [5] = 16, [6] = 60,
		[8] = 0x20, [23] = 1, [24] = 0xfd, [39] = 2,
		[40] = 17, [49] = 53, [50] = 0xc0, [51] = 0x01, [53] = 8,
	};
	uint8_t record[TRAFFIC_RECORD_SIZE];
	traffic_record(record, ip, sizeof(ip), 0);
	assert(record[3] == sizeof(ip) && record[4] == 6 && record[5] == 17 && record[6] == 0);
	assert(traffic_u16(record + 8) == 49153 && traffic_u16(record + 10) == 53);
	assert(!memcmp(record + 12, ip + 24, 16) && !memcmp(record + 28, ip + 8, 16));

	ip[41] = 5; /* Extension exceeds packet length. */
	traffic_record(record, ip, sizeof(ip), 1);
	assert(record[3] == sizeof(ip) && record[4] == 0 && record[6] == 1);
	ip[41] = 0;
	ip[53] = 32; /* UDP length exceeds packet length. */
	traffic_record(record, ip, sizeof(ip), 0);
	assert(record[4] == 0);
	ip[6] = 44; /* Fragment extension. */
	ip[53] = 8;
	traffic_record(record, ip, sizeof(ip), 0);
	assert(record[4] == 0);
}

int main(void)
{
	ipv4_tcp();
	ipv6_udp_with_extension();
}

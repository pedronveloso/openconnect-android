use strict;
use warnings;
use IO::Socket::INET;

# This fixture port is reachable inside the VPN and is not published by Docker.
my $server = IO::Socket::INET->new(LocalPort => 8000, Listen => 4, ReuseAddr => 1)
    or die "Cannot listen on fixture port: $!";
my $chunk = 'x' x 65536;
my $chunks = 64;
my $bytes = length($chunk) * $chunks;
$SIG{PIPE} = 'IGNORE';

while (my $client = $server->accept()) {
    my $request = <$client> // '';
    while (<$client>) { last if /^\r?$/; }
    if ($request =~ m{^GET /sample\.bin HTTP/}) {
        print $client "HTTP/1.0 200 OK\r\nContent-Length: $bytes\r\n\r\n";
        for (1 .. $chunks) { last unless print $client $chunk; }
    }
    close $client;
}

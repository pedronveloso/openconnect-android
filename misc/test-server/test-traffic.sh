#!/bin/sh
# Run the live traffic regression tests against a running oc-testserver container.
set -eu
cd "$(dirname "$0")/../.."

serial=${1:-}
case "$serial" in
	emulator-*) ;;
	*) echo "Usage: $0 emulator-PORT" >&2; exit 2 ;;
esac

adb_bin="${ANDROID_HOME:+$ANDROID_HOME/platform-tools/}adb"
if [ "$("$adb_bin" -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]; then
	echo "The traffic tests require a disposable emulator." >&2
	exit 2
fi

attempt=0
until certificate=$(docker exec oc-testserver openssl x509 -in /etc/oc/cert.pem -noout -fingerprint -sha1 2>/dev/null); do
	attempt=$((attempt + 1))
	if [ "$attempt" -ge 10 ]; then
		echo "The local ocserv certificate is unavailable. Start misc/test-server/run.sh first." >&2
		exit 1
	fi
	sleep 1
done
fingerprint=$(printf '%s\n' "$certificate" | sed 's/^.*=//; s/://g')
test "${#fingerprint}" -eq 40

./gradlew assembleDebug assembleDebugAndroidTest
"$adb_bin" -s "$serial" install -r -t app/build/outputs/apk/debug/app-debug.apk
"$adb_bin" -s "$serial" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
sdk=$("$adb_bin" -s "$serial" shell getprop ro.build.version.sdk | tr -d '\r')
if [ "$sdk" -ge 33 ]; then
	"$adb_bin" -s "$serial" shell pm grant com.pnvdigital.tunnel android.permission.POST_NOTIFICATIONS
fi
"$adb_bin" -s "$serial" shell cmd appops set com.pnvdigital.tunnel ACTIVATE_VPN allow

report=$(mktemp)
curl_bin=$(mktemp)
trap 'rm -f "$report" "$curl_bin"; "$adb_bin" -s "$serial" shell rm -f /data/local/tmp/pnv-traffic-curl' EXIT
unzip -p app/build/outputs/apk/debug/app-debug.apk assets/raw/arm64-v8a/curl-bin > "$curl_bin"
"$adb_bin" -s "$serial" push "$curl_bin" /data/local/tmp/pnv-traffic-curl
"$adb_bin" -s "$serial" shell chmod 755 /data/local/tmp/pnv-traffic-curl
"$adb_bin" -s "$serial" shell am instrument -w \
	-e class net.openconnect_vpn.android.core.VpnTrafficIntegrationTest \
	-e ocservCertificateSha1 "$fingerprint" \
	com.pnvdigital.tunnel.test/androidx.test.runner.AndroidJUnitRunner > "$report"
cat "$report"
grep -q '^OK (2 tests)' "$report"

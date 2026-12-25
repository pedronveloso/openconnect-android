/*
 * Adapted from OpenVPN for Android
 * Copyright (c) 2012-2013, Arne Schwabe
 * Copyright (c) 2013, Kevin Cernekee
 * All rights reserved.
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301,
 * USA.
 *
 * In addition, as a special exception, the copyright holders give
 * permission to link the code of portions of this program with the
 * OpenSSL library.
 */

package net.openconnect_vpn.android.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.openconnect_vpn.android.data.ProfileServers;
import net.openconnect_vpn.android.data.Rates;
import net.openconnect_vpn.android.data.ServerSession;
import net.openconnect_vpn.android.data.TrafficMeter;
import net.openconnect_vpn.android.data.TunnelTrafficSnapshot;

import java.util.List;

import android.Manifest.permission;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.net.ConnectivityManager;
import android.net.VpnService;
import android.os.*;
import android.preference.PreferenceManager;
import android.util.Log;
import net.openconnect_vpn.android.MainActivity;
import net.openconnect_vpn.android.R;
import net.openconnect_vpn.android.data.Prompts;
import net.openconnect_vpn.android.VpnProfile;
import net.openconnect_vpn.android.api.GrantPermissionsActivity;

import java.net.InetAddress;
import java.util.Date;
import java.util.Locale;

import org.infradead.libopenconnect.LibOpenConnect;
import org.infradead.libopenconnect.LibOpenConnect.VPNStats;

public class OpenVpnService extends VpnService {

	public static final String TAG = "OpenConnect";

	public static final String START_SERVICE = "net.openconnect_vpn.android.START_SERVICE";
	public static final String START_SERVICE_STICKY = "net.openconnect_vpn.android.START_SERVICE_STICKY";
	public static final String ALWAYS_SHOW_NOTIFICATION = "net.openconnect_vpn.android.NOTIFICATION_ALWAYS_VISIBLE";

	public static final String ACTION_VPN_STATUS = "com.pnvdigital.tunnel.VPN_STATUS";
	public static final String EXTRA_CONNECTION_STATE = "net.openconnect_vpn.android.connectionState";
	public static final String EXTRA_UUID = "net.openconnect_vpn.android.UUID";

	// These are valid in the CONNECTED state
	@Nullable
	public VpnProfile profile;
	@Nullable
	public LibOpenConnect.IPInfo ipInfo;
	@Nullable
	public String serverName;
	@Nullable
	public volatile ServerSession sessionServer;
	@Nullable
	public Date startTime;
	/* why the last connection attempt failed, or null; static because the service is
	 * recreated between screens when nothing is connected */
	@Nullable
	public static String lastError;
	/* the profile that lastError belongs to */
	@Nullable
	public static String lastErrorUuid;

	private DeviceStateReceiver mDeviceStateReceiver;
	private SharedPreferences mPrefs;

	private KeepAlive mKeepAlive;
	private int mIdleTimeout;

	private final IBinder mBinder = new LocalBinder();

	private String mUUID;
	private int mStartId;

	private Thread mVPNThread;
	private volatile OpenConnectManagementThread mVPN;

	private UserDialog mDialog;
	private Context mDialogContext;

	private final int NOTIFICATION_ID = 1;
	private static final String NOTIFICATION_CHANNEL_ID = "vpn_input";
	private int mActivityConnections;
	private boolean mNotificationActive;

	/* ongoing notification with the uptime and traffic totals of the session */
	public static final String PREF_STATUS_NOTIFICATION = "status_notification";
	private static final String ACTION_DISCONNECT = "net.openconnect_vpn.android.DISCONNECT";
	private static final int STATUS_NOTIFICATION_ID = 2;
	private static final String STATUS_CHANNEL_ID = "vpn_status";
	private static final int STATUS_REFRESH_MS = 3000;
	private TrafficMeter mStatusMeter = new TrafficMeter();
	private boolean mStatusRefreshing;
	private boolean mDestroyed;

	private final Runnable mStatusRefresh = this::refreshStatus;

	private void refreshStatus() {
		requestStats();
		postStatusNotification();
		mHandler.postDelayed(mStatusRefresh, STATUS_REFRESH_MS);
	}

	private BroadcastReceiver mScreenReceiver;

	/* a field, because SharedPreferences only holds a weak reference to it */
	private final SharedPreferences.OnSharedPreferenceChangeListener mStatusPrefListener =
			(prefs, key) -> {
				if (PREF_STATUS_NOTIFICATION.equals(key)) {
					updateStatusNotification();
				}
			};

	private int mConnectionState = OpenConnectManagementThread.STATE_DISCONNECTED;
	private String mConnectionStateNames[];
	private VPNStats mStats = new VPNStats();

	private VPNLog mVPNLog = new VPNLog();
	private Handler mHandler = new Handler();

	public class LocalBinder extends Binder {
		@NonNull
		public OpenVpnService getService() {
			// Return this instance of LocalService so clients can call public methods
			return OpenVpnService.this;
		}
	}

	@Override
	@Nullable
	public IBinder onBind(Intent intent) {
		String action = intent.getAction();
		if( action !=null && action.equals(START_SERVICE))
			return mBinder;
		else
			return super.onBind(intent);
	}

	@Override
	public void onRevoke() {
		Log.i(TAG, "VPN access has been revoked");
		stopVPN();
	}

	@Override
	public void onCreate() {
		// Restore service state from disk if available
		// This gets overwritten if somebody calls startService()
		mPrefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
		mUUID = mPrefs.getString("service_mUUID", "");

		getSystemService(NotificationManager.class).createNotificationChannel(
				new NotificationChannel(NOTIFICATION_CHANNEL_ID,
						getString(R.string.notification_input_needed),
						NotificationManager.IMPORTANCE_DEFAULT));

		NotificationChannel status = new NotificationChannel(STATUS_CHANNEL_ID,
				getString(R.string.status_notification_channel),
				NotificationManager.IMPORTANCE_LOW);
		status.setShowBadge(false);
		NotificationManager manager = getSystemService(NotificationManager.class);
		manager.createNotificationChannel(status);
		/* left behind if the process was killed while connected */
		manager.cancel(STATUS_NOTIFICATION_ID);

		Runnable onScreenChange = this::updateStatusNotification;
		mScreenReceiver = new BroadcastReceiver() {
			@Override
			public void onReceive(Context context, Intent intent) {
				onScreenChange.run();
			}
		};
		IntentFilter screen = new IntentFilter(Intent.ACTION_SCREEN_ON);
		screen.addAction(Intent.ACTION_SCREEN_OFF);
		if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
			registerReceiver(mScreenReceiver, screen, Context.RECEIVER_NOT_EXPORTED);
		else
			registerReceiver(mScreenReceiver, screen);
		mPrefs.registerOnSharedPreferenceChangeListener(mStatusPrefListener);

		mVPNLog.restoreFromFile(getCacheDir().getAbsolutePath() + "/logdata.ser");
		mConnectionStateNames = getResources().getStringArray(R.array.connection_states);
	}

	@Override
	public void onDestroy() {
		killVPNThread(true);
		mDestroyed = true;
		mPrefs.unregisterOnSharedPreferenceChangeListener(mStatusPrefListener);
		unregisterReceiver(mScreenReceiver);
		mHandler.removeCallbacks(mStatusRefresh);
		getSystemService(NotificationManager.class).cancel(STATUS_NOTIFICATION_ID);
		if (mDeviceStateReceiver != null) {
			this.unregisterReceiver(mDeviceStateReceiver);
		}
		mVPNLog.saveToFile(getCacheDir().getAbsolutePath() + "/logdata.ser");
	}

	private synchronized boolean doStopVPN() {
		if (mVPN != null) {
			mVPN.stopVPN();
			return true;
		}
		return false;
	}

	private void killVPNThread(boolean joinThread) {
		/* a form this connection was waiting on can no longer be answered */
		Prompts.clear();
		if (doStopVPN() && joinThread) {
			try {
				mVPNThread.join(1000);
			} catch (InterruptedException e) {
				Log.e(TAG, "OpenConnect thread did not exit");
			}
		}
	}

	private PendingIntent getMainActivityIntent() {
		// Touching "Configure" on the system VPN dialog will restore the app
		// (same as clicking the launcher icon)
		Intent intent = new Intent(getBaseContext(), MainActivity.class);
		intent.setAction(Intent.ACTION_MAIN);
		intent.addCategory(Intent.CATEGORY_LAUNCHER);

		PendingIntent startLW = PendingIntent.getActivity(this, 0,
				intent, PendingIntent.FLAG_IMMUTABLE);
		return startLW;
	}

	@SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void registerDeviceStateReceiver(OpenVPNManagement management) {
		// Registers BroadcastReceiver to track network connection changes.
		IntentFilter filter = new IntentFilter();
		filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
		filter.addAction(DeviceStateReceiver.PREF_CHANGED);
		filter.addAction(Intent.ACTION_SCREEN_OFF);
		filter.addAction(Intent.ACTION_SCREEN_ON);
		mDeviceStateReceiver = new DeviceStateReceiver(management, mPrefs);
		if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
			registerReceiver(mDeviceStateReceiver, filter, Context.RECEIVER_EXPORTED);
		else
			registerReceiver(mDeviceStateReceiver, filter);
	}

	@SuppressLint("UnspecifiedRegisterReceiverFlag")
    private synchronized void registerKeepAlive() {
		String DNSServer = "8.8.8.8";
		try {
			String dns = ipInfo.DNS.get(0);
			if (InetAddress.getByName(dns) != null) {
				DNSServer = dns;
			}
		} catch (IndexOutOfBoundsException e) {
			/* empty DNS server list */
		} catch (Exception e) {
			if (Log.isLoggable(TAG, Log.INFO)) {
				Log.i(TAG, "server DNS IP is bogus, falling back to " + DNSServer + " for KeepAlive", e);
			}
		}

		// set to 40% of the server's idle timeout value, to buy a little margin in case
		// the first 1-2 attempts fail
		int idle = this.mIdleTimeout;
		if (idle < 60 || idle > 7200)
			idle = 1800;
		idle = idle * 4 / 10;
		if (Log.isLoggable(TAG, Log.DEBUG)) {
			Log.d(TAG, "calculated KeepAlive interval: " + idle + " seconds");
		}

		IntentFilter filter = new IntentFilter(KeepAlive.ACTION_KEEPALIVE_ALARM);
		mKeepAlive = new KeepAlive(idle, DNSServer, mDeviceStateReceiver);
		if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
			registerReceiver(mKeepAlive, filter, Context.RECEIVER_NOT_EXPORTED);
		else
			registerReceiver(mKeepAlive, filter);
		mKeepAlive.start(this);
	}

	private void unregisterReceivers() {
		try {
			if (mDeviceStateReceiver != null) {
				unregisterReceiver(mDeviceStateReceiver);
			}
			mDeviceStateReceiver = null;
		} catch (IllegalArgumentException iae) {
			// catch "Receiver not registered" error
			Log.w(TAG, "can't unregister DeviceStateReceiver", iae);
		}

		try {
			if (mKeepAlive != null) {
				mKeepAlive.stop(this);
				unregisterReceiver(mKeepAlive);
			}
			mKeepAlive = null;
		} catch (IllegalArgumentException iae) {
			Log.w(TAG, "can't unregister KeepAlive", iae);
		}
	}

	@Override
	public int onStartCommand(Intent intent, int flags, int startId) {

		if (intent == null) {
			Log.e(TAG, "OpenVpnService started with null intent");
			stopSelf();
			return START_NOT_STICKY;
		}

		String action = intent.getAction();
		if (ACTION_DISCONNECT.equals(action)) {
			stopVPN();
			return START_NOT_STICKY;
		}
		if (START_SERVICE.equals(action)) {
			return START_NOT_STICKY;
		} else if (START_SERVICE_STICKY.equals(action)) {
			return START_REDELIVER_INTENT;
		}

		// Extract information from the intent.
		String intentUUID = intent.getStringExtra(EXTRA_UUID);
		if (intentUUID != null)
			mUUID = intentUUID;

		if (mUUID == null) {
			return START_NOT_STICKY;
		}
		mPrefs.edit().putString("service_mUUID", mUUID).apply();

		profile = ProfileManager.get(mUUID);
		if (profile == null) {
			return START_NOT_STICKY;
		}

		killVPNThread(true);
		lastError = null;
		sessionServer = ProfileServers.session(profile.mPrefs);
		OpenConnectManagementThread session =
				new OpenConnectManagementThread(getApplicationContext(), profile, this, sessionServer);
		synchronized (this) {
			mStats = new VPNStats();
			// The previous thread can still be winding down after the bounded join.
			mStartId = startId;
			mConnectionState = OpenConnectManagementThread.STATE_CONNECTING;
			mVPN = session;
		}

		mVPNThread = new Thread(session, "OpenVPNManagementThread");
		mVPNThread.start();

		unregisterReceivers();
		registerDeviceStateReceiver(session);

		ProfileManager.setConnectedVpnProfile(profile);

		return START_NOT_STICKY;
	}

	@NonNull
	public Builder getVpnServiceBuilder() {
		VpnService.Builder b = new VpnService.Builder();
		b.setSession(profile.mName);
		b.setConfigureIntent(getMainActivityIntent());
		/* The builder defaults to metered, which makes apps that only sync
		 * over unmetered networks (Google Photos, for one) wait for a
		 * connection while the VPN is up. The underlying network's own
		 * meteredness still applies, as no underlying networks are set. */
		b.setMetered(false);
		return b;
	}

	// From: https://stackoverflow.com/questions/3758606/how-can-i-convert-byte-size-into-a-human-readable-format-in-java
	@NonNull
	public static String humanReadableByteCount(long bytes, boolean mbit) {
		if(mbit)
			bytes = bytes *8;
		int unit = mbit ? 1000 : 1024;
		if (bytes < unit)
			return bytes + (mbit ? " bit" : " B");

		int exp = (int) (Math.log(bytes) / Math.log(unit));
		String pre = (mbit ? "kMGTPE" : "KMGTPE").charAt(exp-1) + (mbit ? "" : "");
		if(mbit)
			return String.format(Locale.getDefault(),"%.1f %sbit", bytes / Math.pow(unit, exp), pre);
		else
			return String.format(Locale.getDefault(),"%.1f %sB", bytes / Math.pow(unit, exp), pre);
	}

	@NonNull
	public static String formatElapsedTime(long startTime) {
		StringBuilder sb = new StringBuilder();
		startTime = (new Date().getTime() - startTime) / 1000;
		if (startTime >= 60 * 60 * 24) {
			// days
			sb.append(String.format(Locale.getDefault(),"%1$d:", startTime / (60 * 60 * 24)));
		}
		if (startTime >= 60 * 60) {
			// hours
			startTime %= 60 * 60 * 24;
			sb.append(String.format(Locale.getDefault(), "%1$02d:", startTime / (60 * 60)));
			startTime %= 60 * 60;
		}
		// minutes:seconds
		sb.append(String.format(Locale.getDefault(), "%1$02d:%2$02d", startTime / 60, startTime % 60));
		return sb.toString();
	}

	/* called from the activity on broadcast receipt, or startup */
	public synchronized void startActiveDialog(@NonNull Context context) {
		if (mDialog != null && mDialogContext == null) {
			mDialogContext = context;
			mDialog.onStart(context);
		}
	}

	/* called when the activity shuts down (mDialog will be re-rendered when the activity starts again) */
	public synchronized void stopActiveDialog(@NonNull Context context) {
		if (mDialogContext != context) {
			return;
		}
		if (mDialog != null) {
			mDialog.onStop(mDialogContext);
		}
		mDialogContext = null;
	}

	private synchronized void setDialog(Context context, UserDialog dialog) {
		mDialogContext = context;
		mDialog = dialog;
	}

	private void updateNotification() {
		if (mDialog != null && mActivityConnections == 0 && !mNotificationActive) {
			mNotificationActive = true;

			Notification.Builder builder = new Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
		            .setSmallIcon(R.drawable.ic_stat_vpn)
		            .setContentTitle(getString(R.string.notification_input_needed))
		            .setContentText(getString(R.string.notification_touch_here, getString(R.string.app)))
		            .setContentIntent(getMainActivityIntent());

            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            manager.notify(NOTIFICATION_ID, builder.build());
            mNotificationActive = true;
		} else if ((mDialog == null || mActivityConnections > 0) && mNotificationActive) {
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            manager.cancel(NOTIFICATION_ID);
            mNotificationActive = false;
		}
	}

	/* Starts or stops the refresh loop to match the state, screen and setting. */
	private void updateStatusNotification() {
		if (mDestroyed) {
			return;
		}
		boolean show = getConnectionState() == OpenConnectManagementThread.STATE_CONNECTED &&
				mPrefs.getBoolean(PREF_STATUS_NOTIFICATION, true);
		/* with the screen off the notification stays, but isn't refreshed */
		boolean refresh = show && getSystemService(PowerManager.class).isInteractive();

		if (refresh && !mStatusRefreshing) {
			mHandler.post(mStatusRefresh);
		} else if (!refresh) {
			mHandler.removeCallbacks(mStatusRefresh);
		}
		mStatusRefreshing = refresh;

		if (!show) {
			getSystemService(NotificationManager.class).cancel(STATUS_NOTIFICATION_ID);
		}
	}

	/* the name the server list gives the gateway, else the host we connected to */
	private String statusTitle() {
		ServerSession session = sessionServer;
		if (session != null && !session.getName().isEmpty()) {
			return session.getName();
		}
		return session != null ? session.getAddress() : serverName;
	}

	private void postStatusNotification() {
		VPNStats stats = getStats();
		Rates rates = mStatusMeter.rates(stats, SystemClock.elapsedRealtime());
		String text = getString(R.string.status_notification_speed,
				humanReadableByteCount(rates.getRx(), false),
				humanReadableByteCount(rates.getTx(), false)) + "\n" +
				getString(R.string.status_notification_totals,
						humanReadableByteCount(stats.rxBytes, false),
						humanReadableByteCount(stats.txBytes, false));
		Notification.Builder builder = new Notification.Builder(this, STATUS_CHANNEL_ID)
				.setSmallIcon(R.drawable.ic_stat_vpn)
				.setContentTitle(statusTitle())
				.setContentText(text)
				.setStyle(new Notification.BigTextStyle().bigText(text))
				.setContentIntent(getMainActivityIntent())
				.addAction(new Notification.Action.Builder(
						Icon.createWithResource(this, R.drawable.ic_close),
						getString(R.string.disconnect),
						PendingIntent.getService(this, 0,
								new Intent(this, OpenVpnService.class).setAction(ACTION_DISCONNECT),
								PendingIntent.FLAG_IMMUTABLE))
						.build())
				.setCategory(Notification.CATEGORY_SERVICE)
				.setOngoing(true)
				.setOnlyAlertOnce(true)
				.setWhen(startTime.getTime())
				.setShowWhen(true)
				.setUsesChronometer(true);
		getSystemService(NotificationManager.class).notify(STATUS_NOTIFICATION_ID, builder.build());
	}

	private void wakeUpActivity() {
		mHandler.post(() -> {
			Intent vpnstatus = new Intent(ACTION_VPN_STATUS).setPackage(getPackageName());
			vpnstatus.putExtra(EXTRA_CONNECTION_STATE, mConnectionState);
			vpnstatus.putExtra(EXTRA_UUID, mUUID);
			sendBroadcast(vpnstatus, permission.ACCESS_NETWORK_STATE);

			updateNotification();
			updateStatusNotification();

			if (mConnectionState == OpenConnectManagementThread.STATE_CONNECTED &&
					mKeepAlive == null) {
				registerKeepAlive();
			}
		});
	}

	public void updateActivityRefcount(int num) {
		mActivityConnections += num;
		updateNotification();
	}

	/* called from the VPN thread; blocks until user responds */
	@NonNull
	public Object promptUser(@NonNull UserDialog dialog) {
		Object ret;

		ret = dialog.earlyReturn();
		if (ret != null) {
			return ret;
		}

		if (dialog instanceof ErrorDialog) {
			lastError = ((ErrorDialog) dialog).mMessage;
			lastErrorUuid = mUUID;
		}
		setDialog(null, dialog);
		wakeUpActivity();
		ret = mDialog.waitForResponse();

		setDialog(null, null);
		return ret;
	}

	synchronized void threadDone(OpenConnectManagementThread session) {
		if (mVPN != session) return;
		final int startId = mStartId;

		Log.i(TAG, "VPN thread has terminated");
		mVPN = null;
		mHandler.post(() -> {
			if (stopSelfResult(startId) == false) {
				Log.w(TAG, "not stopping service due to startId mismatch");
			} else {
				unregisterReceivers();
			}
		});
	}

	synchronized void setConnectionState(OpenConnectManagementThread session, int state) {
		if (mVPN != session) return;
		if (state == OpenConnectManagementThread.STATE_CONNECTED &&
				mConnectionState != OpenConnectManagementThread.STATE_CONNECTED) {
			startTime = new Date();
			mStatusMeter = new TrafficMeter();
		}
		mConnectionState = state;
		wakeUpActivity();
	}

	public synchronized int getConnectionState() {
		return mConnectionState;
	}

	@NonNull
	public String getConnectionStateName() {
		return mConnectionStateNames[getConnectionState()];
	}

	public void requestStats() {
		OpenConnectManagementThread session = mVPN;
		if (session != null) {
			session.requestStats();
		}
	}

	synchronized void setStats(OpenConnectManagementThread session, @Nullable VPNStats stats) {
		if (mVPN != session) return;
		if (stats != null) {
			mStats = stats;
		}
		wakeUpActivity();
	}

	@Nullable
	public synchronized TunnelTrafficSnapshot getTunnelTraffic() {
		OpenConnectManagementThread session = mVPN;
		if (mConnectionState != OpenConnectManagementThread.STATE_CONNECTED || session == null) {
			return null;
		}
		return session.getTunnelTraffic();
	}

	@NonNull
	public synchronized VPNStats getStats() {
		return mStats;
	}

	public synchronized void setIPInfo(@NonNull LibOpenConnect.IPInfo ipInfo, @Nullable String serverName, int idleTimeout) {
		this.ipInfo = ipInfo;
		this.serverName = serverName;
		this.mIdleTimeout = idleTimeout;
	}

	public void setLogListener(@Nullable Runnable listener) {
		mVPNLog.setListener(listener);
	}

	@NonNull
	public List<VPNLogItem> getLogEntries() {
		return mVPNLog.entries();
	}

	public void log(int level, @NonNull String msg) {
		mHandler.post(() -> mVPNLog.add(level, msg));
	}

	public void clearLog() {
		mVPNLog.clear();
	}

	@NonNull
	public String dumpLog() {
		return mVPNLog.dump();
	}

	@Nullable
	public String getReconnectName() {
		VpnProfile p = ProfileManager.get(mUUID);
		return p == null ? null : p.getName();
	}

	public void applyAppFilter() {
		if (mVPN != null && mConnectionState == OpenConnectManagementThread.STATE_CONNECTED) {
			mVPN.applyAppFilter();
		}
	}

	public void applyDirectSites() {
		if (mVPN != null && mConnectionState == OpenConnectManagementThread.STATE_CONNECTED) {
			mVPN.applyDirectSites();
		}
	}

	public void startReconnectActivity(@NonNull Context context) {
		context.startActivity(getReconnectIntent(context));
	}

	/* starts a connection with the last used profile */
	@NonNull
	public Intent getReconnectIntent(@NonNull Context context) {
		Intent intent = new Intent(context, GrantPermissionsActivity.class);
		intent.putExtra(getPackageName() + GrantPermissionsActivity.EXTRA_UUID, mUUID);
		return intent;
	}

	public void stopVPN() {
		killVPNThread(false);
		ProfileManager.setConnectedVpnProfileDisconnected();
	}
}

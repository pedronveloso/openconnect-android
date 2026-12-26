/*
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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.UUID;

import net.openconnect_vpn.android.VpnProfile;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.net.Uri;
import android.preference.PreferenceManager;
import timber.log.Timber;

public class ProfileManager {
	public static final String TAG = "OpenConnect";

	@NonNull
	public static String fileSelectKeys[] =
		{ "ca_certificate", "user_certificate", "private_key", "custom_csd_wrapper" };

	private static final String PROFILE_PFX = "profile-";
	private static HashMap<String,VpnProfile> mProfiles;

	private static Application mContext;
	private static SharedPreferences mAppPrefs;

	private static final String ON_BOOT_PROFILE = "onBootProfile";

	private static VpnProfile mLastConnectedVpn=null;

	public static void init(@NonNull Application context) {
		mContext = context;
		mAppPrefs = PreferenceManager.getDefaultSharedPreferences(context);
		mProfiles = new HashMap<String, VpnProfile>();

		File prefsdir = new File(context.getApplicationInfo().dataDir, "shared_prefs");
	    if (prefsdir.exists() && prefsdir.isDirectory()) {
	    	for (String s : prefsdir.list()) {
	    		if (s.startsWith(PROFILE_PFX)) {
	    			SharedPreferences p = context.getSharedPreferences(s.replaceFirst(".xml", ""),
	    					Activity.MODE_PRIVATE);
	    			VpnProfile entry = new VpnProfile(p);
	    			if (!entry.isValid()) {
	    				Timber.tag(TAG).w("removing bogus profile '%s'", s);
	    				File f = new File(s);
	    				f.delete();
	    			} else {
	    				mProfiles.put(entry.getUUIDString(), entry);
	    			}
	    		}
	    	}
	    }
	}

	@NonNull
	public synchronized static Collection<VpnProfile> getProfiles() {
		init(mContext);
		return mProfiles.values();
	}

	@Nullable
	public synchronized static VpnProfile get(@Nullable String key) {
		return key == null ? null : mProfiles.get(key);
	}

	@NonNull
	public static String getPrefsName(@NonNull String uuid) {
		return PROFILE_PFX + uuid;
	}

	private static String capitalize(String in) {
		if (in.length() <= 4) {
			// These are almost always abbreviations
			return in.toUpperCase(Locale.getDefault());
		} else {
			// Longer names -> capitalize first letter only
			return Character.toUpperCase(in.charAt(0)) + in.substring(1);
		}
	}

	private static String makeProfName(String s, int index) {
		String orig = s;
		String suffix;

		if (index > 0) {
			suffix = " (" + index + ")";
		} else {
			suffix = "";
		}

		// leave IP addresses alone
		if ((s.matches("[0-9.]+") && s.matches(".*\\..*")) ||
			(s.matches("[0-9a-fA-F:]+") && s.matches(".*:.*"))) {
			return s + suffix;
		}

		// try to parse the hostname out of an URL
		if (s.matches(".*/.*")) {
			if (!s.matches("https://.*")) {
				s = "https://" + s;
			}

			s = Uri.parse(s).getHost();
			if (s == null || s.trim().equals("")) {
				// failed
				return orig + suffix;
			}
		}

		String ss[] = s.split("\\.");
		if (ss.length < 2) {
			// unqualified hostname (or junk)
			return capitalize(s) + suffix;
		}

		// Try to find the first private part of the FQDN.
		// This should probably use something like the Apache Public Suffix List, but it's not
		// worth the trouble right now.
		int i = ss.length - 1;
		if (ss[i].length() <= 2 && i > 1) {
			// if the TLD looks like a country code, check for a public SLD like .co
			String sld = ss[i - 1];
			if (sld.length() <= 2 || sld.equals("com")) {
				i--;
			}
		}

		s = ss[i - 1];
		if (s.length() < 2) {
			return orig + suffix;
		} else {
			return capitalize(s) + suffix;
		}
	}

	@SuppressLint("ApplySharedPref")
	@NonNull
	public synchronized static VpnProfile create(@NonNull String hostname) {
		String profName;

		// generate a non-conflicting name if necessary
		for (int i = 0; ; i++) {
			profName = makeProfName(hostname, i);
			if (getProfileByName(profName) == null) {
				break;
			}
		}

		String uuid = UUID.randomUUID().toString();
		SharedPreferences p = mContext.getSharedPreferences(getPrefsName(uuid), Activity.MODE_PRIVATE);
		/* commit, not apply: init() finds profiles by listing the preference files,
		 * so this one has to exist before anything reads the list again */
		p.edit().putString("server_address", hostname).commit();

		VpnProfile profile = new VpnProfile(p, uuid, profName);
		mProfiles.put(uuid, profile);
		return profile;
	}

	@Nullable
	public synchronized static VpnProfile getProfileByName(@NonNull String name) {
		String lower = name.toLowerCase(Locale.getDefault());
		for (VpnProfile vpnp : mProfiles.values()) {
			String vname = vpnp.getName().toLowerCase(Locale.getDefault());
			if(vname.equals(lower)) {
				return vpnp;
			}
		}
		return null;
	}

	private static String getCertFilename(VpnProfile profile, String key) {
		return 	"cert." + profile.getUUIDString() + "." + key;
	}

	@NonNull
	public static String getCertPath() {
		return mContext.getFilesDir().getPath() + File.separator;
	}

	public synchronized static void deleteFilePref(@NonNull VpnProfile profile, @NonNull String key) {
		String oldVal = profile.mPrefs.getString(key, null);
		if (getCertFilename(profile, key).equals(oldVal)) {
			File f = new File(getCertPath() + oldVal);
			if (!f.delete()) {
				Timber.tag(TAG).w("error deleting %s", oldVal);
			}
		}
	}

	@Nullable
	public synchronized static String storeFilePref(@NonNull VpnProfile profile, @NonNull String key, @NonNull Uri fromPath) {
		String filename = getCertFilename(profile, key);
		String toPath = getCertPath() + filename;

		try (InputStream in = mContext.getContentResolver().openInputStream(fromPath)) {
			File outFile = new File(toPath);
			try (FileOutputStream out = new FileOutputStream(outFile)) {
				byte[] buf = new byte[65536];
				for (int n; (n = in.read(buf)) >= 0; ) {
					out.write(buf, 0, n);
				}
			}

			outFile.setExecutable(true);

			return filename;
		} catch (Exception e) {
			Timber.tag(TAG).e(e, "error copying %s -> %s", fromPath, toPath);

			try {
				new File(toPath).delete();
			} catch (Exception ee) {
			}

			return null;
		}
	}

	public synchronized static boolean delete(@NonNull String uuid) {
		VpnProfile profile = get(uuid);
		if (profile == null) {
			Timber.tag(TAG).w("error looking up profile %s", uuid);
			return false;
		}

		for (String key : fileSelectKeys) {
			deleteFilePref(profile, key);
		}

		mProfiles.remove(uuid);

		File f = new File(mContext.getApplicationInfo().dataDir + File.separator +
				"shared_prefs" + File.separator + PROFILE_PFX + uuid + ".xml");

		if (f.delete()) {
			Timber.tag(TAG).i("deleted profile %s", uuid);
			return true;
		} else {
			Timber.tag(TAG).w("error deleting profile %s", uuid);
			return false;
		}
	}

	public synchronized static void setConnectedVpnProfileDisconnected() {
		mLastConnectedVpn = null;
		mAppPrefs.edit()
			.remove(ON_BOOT_PROFILE)
			.apply();
	}

	public synchronized static void setConnectedVpnProfile(@NonNull VpnProfile connectedProfile) {
		mLastConnectedVpn = connectedProfile;
		mAppPrefs.edit()
			.putString(ON_BOOT_PROFILE, connectedProfile.getUUIDString())
			.apply();
	}

	@Nullable
	public static VpnProfile getLastConnectedVpn() {
		return mLastConnectedVpn;
	}

}


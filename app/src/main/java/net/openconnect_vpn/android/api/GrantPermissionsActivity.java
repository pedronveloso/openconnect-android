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

package net.openconnect_vpn.android.api;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.openconnect_vpn.android.R;
import net.openconnect_vpn.android.core.OpenVpnService;
import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;

public class GrantPermissionsActivity extends Activity {
	public static final String EXTRA_START_ACTIVITY = ".start_activity";
	public static final String EXTRA_UUID = ".UUID";

	private String mUUID;
	private String mStartActivity;

	@Override
	protected void onCreate(@Nullable Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);

		Intent myIntent = getIntent();
		mUUID = myIntent.getStringExtra(getPackageName() + EXTRA_UUID);
		if (mUUID == null) {
			finish();
			return;
		}
		mStartActivity = myIntent.getStringExtra(getPackageName() + EXTRA_START_ACTIVITY);

		/* a recreated activity still has its earlier request outstanding */
		if (savedInstanceState == null && !requestRuntimePermissions()) {
			prepareVpn();
		}
	}

	/* Returns true if a permission dialog was opened. */
	private boolean requestRuntimePermissions() {
		List<String> wanted = new ArrayList<String>();
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			wanted.add(Manifest.permission.POST_NOTIFICATIONS);
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
			wanted.add(Manifest.permission.ACCESS_LOCAL_NETWORK);
		}
		wanted.removeIf(p -> checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED);
		if (wanted.isEmpty()) {
			return false;
		}
		requestPermissions(wanted.toArray(new String[0]), 0);
		return true;
	}

	/* Neither permission is required to connect, so carry on whatever the answer. */
	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
			@NonNull int[] grantResults) {
		prepareVpn();
	}

	private void prepareVpn() {
		Intent prepIntent;
		try {
			prepIntent = VpnService.prepare(this);
		} catch (Exception e) {
			finish();
			return;
		}

		if (prepIntent != null) {
			try {
				startActivityForResult(prepIntent, 0);
			} catch (Exception e) {
				finish();
				return;
			}
		} else {
			onActivityResult(0, RESULT_OK, null);
		}
	}

	/* Called by Android OS after user clicks "OK" on VpnService.prepare() dialog */
	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		setResult(resultCode);

		if (resultCode == RESULT_OK) {
	    	Intent intent = new Intent(getBaseContext(), OpenVpnService.class);
	    	intent.putExtra(OpenVpnService.EXTRA_UUID, mUUID);
	    	startService(intent);

	    	if (mStartActivity != null) {
	    		intent = new Intent();
	    		intent.setClassName(this, mStartActivity);
	    		startActivity(intent);
	    	}
		}
		finish();
	}
}

/*
 * Copyright (c) 2024, OpenConnect for Android contributors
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

package net.openconnect_vpn.android;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.openconnect_vpn.android.core.OpenVpnService;
import net.openconnect_vpn.android.core.ProfileManager;
import net.openconnect_vpn.android.core.VPNConnector;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

/*
 * Full-screen picker used by the per-app VPN feature.  It lists every installed
 * application that requests INTERNET access and lets the user toggle which ones
 * are part of the per-app set for a given profile.  The selection is persisted
 * as a StringSet (of package names) in the profile's own SharedPreferences under
 * PREF_KEY, mirroring the storage used elsewhere in the app.
 */
public class AppListActivity extends Activity {

	public static final String EXTRA_PROFILE_UUID =
			"net.openconnect_vpn.android.profileUUID";
	public static final String PREF_KEY = "per_app_list";
	/* set when opened while connected: changes are applied by a button */
	public static final String EXTRA_LIVE = "net.openconnect_vpn.android.liveSplitTunnel";
	private static final String PREF_MODE = "per_app_mode";
	private static final String STATE_SELECTED = "selected";

	private static final int MENU_SHOW_SELECTED = 1;
	private static final int MENU_SHOW_SYSTEM = 2;

	private final Set<String> mSelected = new HashSet<String>();
	private final List<AppEntry> mAllApps = new ArrayList<AppEntry>();

	private String mUUID;
	private boolean mLive;
	/* "only selected apps" mode: ticked apps use the VPN instead of bypassing it */
	private boolean mInclude;
	private boolean mAllMode;
	private final Set<String> mOriginal = new HashSet<String>();
	private Button mApply;
	private VPNConnector mConn;
	private AppAdapter mAdapter;
	private ListView mListView;
	private ProgressBar mProgress;

	/* current search text and "show only selected apps" toggle; both feed applyFilter() */
	private String mQuery = "";
	private boolean mShowSelectedOnly = false;

	/* whether to include system apps; off by default to keep the list small and
	 * responsive.  Toggling it re-runs loadApps(). */
	private boolean mShowSystemApps = false;

	/* bumped on each loadApps() so a slow background load whose toggle state is
	 * now stale can be discarded instead of clobbering a newer one */
	private int mLoadGeneration = 0;

	private static class AppEntry {
		final String pkg;
		final CharSequence label;
		final ApplicationInfo info;
		Drawable icon;

		AppEntry(String pkg, CharSequence label, ApplicationInfo info) {
			this.pkg = pkg;
			this.label = label;
			this.info = info;
		}
	}

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		SystemBarInsets.apply(this);

		mUUID = getIntent().getStringExtra(EXTRA_PROFILE_UUID);
		if (mUUID == null) {
			finish();
			return;
		}

		SharedPreferences prefs = getProfilePrefs();
		mLive = getIntent().getBooleanExtra(EXTRA_LIVE, false);
		String mode = prefs.getString(PREF_MODE, "all");
		mInclude = mode.equals("include");
		/* in "all" mode a stored list is not in effect, so nothing is ticked */
		mAllMode = mode.equals("all");
		if (!mAllMode) {
			mOriginal.addAll(prefs.getStringSet(PREF_KEY, new HashSet<String>()));
		}
		if (savedInstanceState != null && savedInstanceState.containsKey(STATE_SELECTED)) {
			mSelected.addAll(savedInstanceState.getStringArrayList(STATE_SELECTED));
		} else {
			mSelected.addAll(mOriginal);
		}

		setContentView(R.layout.app_list);
		if (!mLive) {
			setTitle(mAllMode ? R.string.split_tunnel_button : R.string.per_app_list_pick);
		} else {
			setTitle(mInclude ? R.string.per_app_live_include_title
					: R.string.split_tunnel_button);
		}

		mApply = (Button) findViewById(R.id.app_apply);
		if (mLive) {
			mApply.setVisibility(View.VISIBLE);
			mApply.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					apply();
				}
			});
			mConn = new VPNConnector(this, false) {
				@Override
				public void onUpdate(OpenVpnService service) {
				}
			};
			updateApply();
		}

		mProgress = (ProgressBar) findViewById(R.id.app_progress);
		mListView = (ListView) findViewById(R.id.app_list);
		mAdapter = new AppAdapter(this);
		mListView.setAdapter(mAdapter);
		mListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				AppEntry entry = mAdapter.getItem(position);
				if (entry == null) {
					return;
				}
				if (mSelected.contains(entry.pkg)) {
					mSelected.remove(entry.pkg);
				} else {
					mSelected.add(entry.pkg);
				}
				updateApply();
				/* in "selected only" mode, a de-selected app should drop out
				 * of the list; otherwise just refresh the checkbox in place */
				if (mShowSelectedOnly) {
					mAdapter.applyFilter();
				} else {
					mAdapter.notifyDataSetChanged();
				}
			}
		});

		EditText search = (EditText) findViewById(R.id.app_search);
		search.addTextChangedListener(new TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
			@Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
			@Override
			public void afterTextChanged(Editable s) {
				mQuery = s.toString();
				mAdapter.applyFilter();
			}
		});

		loadApps();
	}

	private SharedPreferences getProfilePrefs() {
		return getSharedPreferences(ProfileManager.getPrefsName(mUUID), Context.MODE_PRIVATE);
	}

	private void loadApps() {
		final int generation = ++mLoadGeneration;
		mProgress.setVisibility(View.VISIBLE);
		final PackageManager pm = getPackageManager();
		final String ownPkg = getPackageName();
		final boolean showSystem = mShowSystemApps;
		final boolean live = mLive;
		/* snapshot the selection so a previously-selected system app stays visible
		 * even while system apps are hidden */
		final Set<String> selected = new HashSet<String>(mSelected);

		new Thread(new Runnable() {
			@Override
			public void run() {
				final List<AppEntry> loaded = new ArrayList<AppEntry>();
				List<ApplicationInfo> apps = pm.getInstalledApplications(0);
				for (ApplicationInfo ai : apps) {
					if (ai.packageName.equals(ownPkg)) {
						continue;
					}
					/* only show apps that can actually use the network */
					if (pm.checkPermission(Manifest.permission.INTERNET, ai.packageName)
							!= PackageManager.PERMISSION_GRANTED) {
						continue;
					}
					/* skip system apps unless the user opted in (or the app is
					 * already selected, so it remains removable) */
					if (!showSystem && isSystemApp(ai) && !selected.contains(ai.packageName)) {
						continue;
					}
					AppEntry entry = new AppEntry(ai.packageName, ai.loadLabel(pm), ai);
					/* decode the icon here, off the UI thread, so scrolling the
					 * list doesn't stutter loading icons on demand */
					entry.icon = ai.loadIcon(pm);
					loaded.add(entry);
				}
				Collections.sort(loaded, new Comparator<AppEntry>() {
					@Override
					public int compare(AppEntry a, AppEntry b) {
						/* while connected, show the ticked apps first */
						if (live && selected.contains(a.pkg) != selected.contains(b.pkg)) {
							return selected.contains(a.pkg) ? -1 : 1;
						}
						return a.label.toString().compareToIgnoreCase(b.label.toString());
					}
				});
				runOnUiThread(new Runnable() {
					@Override
					public void run() {
						/* a newer load has since been started; drop this result */
						if (generation != mLoadGeneration) {
							return;
						}
						mProgress.setVisibility(View.GONE);
						mAllApps.clear();
						mAllApps.addAll(loaded);
						mAdapter.applyFilter();
						updateApply();
					}
				});
			}
		}).start();
	}

	/* A "system" app for our purposes is one shipped in the system image that the
	 * user hasn't updated.  User-updated system apps (e.g. a preinstalled browser
	 * that received updates) are treated as regular apps and stay visible. */
	private static boolean isSystemApp(ApplicationInfo ai) {
		return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
				&& (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
	}

	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		MenuItem selected = menu.add(Menu.NONE, MENU_SHOW_SELECTED, Menu.NONE,
				R.string.per_app_show_selected);
		selected.setCheckable(true);
		selected.setChecked(mShowSelectedOnly);
		selected.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);

		MenuItem system = menu.add(Menu.NONE, MENU_SHOW_SYSTEM, Menu.NONE,
				R.string.per_app_show_system);
		system.setCheckable(true);
		system.setChecked(mShowSystemApps);
		system.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
		return true;
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		if (item.getItemId() == MENU_SHOW_SELECTED) {
			mShowSelectedOnly = !mShowSelectedOnly;
			item.setChecked(mShowSelectedOnly);
			if (mAdapter != null) {
				mAdapter.applyFilter();
			}
			return true;
		}
		if (item.getItemId() == MENU_SHOW_SYSTEM) {
			mShowSystemApps = !mShowSystemApps;
			item.setChecked(mShowSystemApps);
			/* the set of loaded apps changes, so re-fetch */
			loadApps();
			return true;
		}
		return super.onOptionsItemSelected(item);
	}

	@Override
	protected void onPause() {
		super.onPause();
		/* persist the selection whenever we leave the screen; while connected
		 * only the Apply button saves, so that Back discards the changes */
		if (!mLive && mUUID != null) {
			SharedPreferences.Editor edit = getProfilePrefs().edit();
			if (!mAllMode) {
				edit.putStringSet(PREF_KEY, new HashSet<String>(mSelected));
			} else if (!mSelected.isEmpty()) {
				/* ticking apps on a profile that sends everything through the
				 * VPN means they should go direct */
				edit.putString(PREF_MODE, "exclude")
						.putStringSet(PREF_KEY, new HashSet<String>(mSelected));
				/* from here on the list is in effect, unticking included */
				mAllMode = false;
			}
			edit.apply();
		}
	}

	@Override
	protected void onSaveInstanceState(Bundle outState) {
		super.onSaveInstanceState(outState);
		outState.putStringArrayList(STATE_SELECTED, new ArrayList<String>(mSelected));
	}

	@Override
	protected void onDestroy() {
		if (mConn != null) {
			mConn.unbind();
		}
		super.onDestroy();
	}

	private void updateApply() {
		if (!mLive) {
			return;
		}
		boolean valid = true;
		if (mInclude) {
			/* at least one ticked app has to be installed */
			valid = false;
			for (AppEntry e : mAllApps) {
				valid |= mSelected.contains(e.pkg);
			}
		}
		mApply.setEnabled(valid && !mSelected.equals(mOriginal));
	}

	private void apply() {
		getProfilePrefs().edit()
				.putString(PREF_MODE, mInclude ? "include" : "exclude")
				.putStringSet(PREF_KEY, new HashSet<String>(mSelected))
				.apply();
		OpenVpnService service = mConn.service;
		if (service != null && service.profile != null
				&& mUUID.equals(service.profile.getUUIDString())) {
			service.applyAppFilter();
		}
		finish();
	}

	private class AppAdapter extends ArrayAdapter<AppEntry> {
		private final LayoutInflater mInflater;

		AppAdapter(Context ctx) {
			super(ctx, 0);
			mInflater = LayoutInflater.from(ctx);
		}

		/* rebuild the visible list from mAllApps, honouring both the search
		 * text (mQuery) and the "show selected only" toggle (mShowSelectedOnly) */
		void applyFilter() {
			setNotifyOnChange(false);
			clear();
			String q = mQuery.trim().toLowerCase(Locale.getDefault());
			for (AppEntry e : mAllApps) {
				if (mShowSelectedOnly && !mSelected.contains(e.pkg)) {
					continue;
				}
				if (q.isEmpty()
						|| e.label.toString().toLowerCase(Locale.getDefault()).contains(q)
						|| e.pkg.toLowerCase(Locale.getDefault()).contains(q)) {
					add(e);
				}
			}
			notifyDataSetChanged();
		}

		@Override
		public View getView(int position, View convertView, ViewGroup parent) {
			View v = convertView;
			if (v == null) {
				v = mInflater.inflate(R.layout.app_list_item, parent, false);
			}
			AppEntry entry = getItem(position);

			ImageView icon = (ImageView) v.findViewById(R.id.app_icon);
			TextView name = (TextView) v.findViewById(R.id.app_name);
			TextView pkg = (TextView) v.findViewById(R.id.app_package);
			CheckBox cb = (CheckBox) v.findViewById(R.id.app_checkbox);

			if (entry != null) {
				if (entry.icon == null) {
					entry.icon = entry.info.loadIcon(getPackageManager());
				}
				icon.setImageDrawable(entry.icon);
				name.setText(entry.label);
				pkg.setText(entry.pkg);
				cb.setChecked(mSelected.contains(entry.pkg));
				TextView route = (TextView) v.findViewById(R.id.app_route);
				route.setText(mInclude ? R.string.per_app_route_vpn
						: R.string.per_app_route_direct);
				route.setVisibility(mLive && mSelected.contains(entry.pkg)
						? View.VISIBLE : View.GONE);
			}
			return v;
		}
	}
}

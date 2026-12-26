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

package net.openconnect_vpn.android;

import androidx.annotation.NonNull;

import com.pedronveloso.logviewer.TimberLogCapture;

import java.io.File;

import net.openconnect_vpn.android.logging.AppLog;
import net.openconnect_vpn.android.core.ProfileManager;

public class Application extends android.app.Application {

	private TimberLogCapture mLogCapture;

	/** What the log screen shows. */
	@NonNull
	public TimberLogCapture getLogCapture() {
		return mLogCapture;
	}

	public void onCreate() {
		super.onCreate();

		// first, so that everything after it is captured
		mLogCapture = AppLog.install(this);
		// the log of older versions
		new File(getCacheDir(), "logdata.ser").delete();

		System.loadLibrary("openconnect");
		System.loadLibrary("stoken");
		ProfileManager.init(this);
	}
}

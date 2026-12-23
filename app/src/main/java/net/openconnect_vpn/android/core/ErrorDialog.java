/*
 * Copyright (c) 2014, Kevin Cernekee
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

import android.content.Context;
import android.content.SharedPreferences;

/*
 * A connection failure. There is no dialog for it: the home screen shows
 * OpenVpnService.lastError, so reaching an activity is enough to have been seen.
 */
public class ErrorDialog extends UserDialog {

	@NonNull
	public String mTitle;
	@NonNull
	public String mMessage;

	public ErrorDialog(@NonNull SharedPreferences prefs, @NonNull String title, @NonNull String message) {
		super(prefs);
		mTitle = title;
		mMessage = message;
	}

	@Override
	public void onStart(@NonNull Context context) {
		super.onStart(context);
		finish(true);
	}
}

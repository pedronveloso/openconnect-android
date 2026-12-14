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

import net.openconnect_vpn.android.data.CertificateResponder;
import net.openconnect_vpn.android.data.Prompt;
import net.openconnect_vpn.android.data.Prompts;

import android.content.Context;
import android.content.SharedPreferences;

public class CertWarningDialog extends UserDialog implements CertificateResponder {

	public static final int RESULT_NO = 0;
	public static final int RESULT_ONCE = 1;
	public static final int RESULT_ALWAYS = 2;

	public String mHostname;
	public String mCertSHA1;
	public String mReason;

	public CertWarningDialog(SharedPreferences prefs, String hostname, String certSHA1, String reason) {
		super(prefs);
		mHostname = hostname;
		mCertSHA1 = certSHA1;
		mReason = reason;
	}

	@Override
	public Object earlyReturn() {
		return null;
	}

	@Override
	public void onStart(Context context) {
		super.onStart(context);
		Prompts.show(new Prompt.Certificate(mHostname, mReason, mCertSHA1, this));
	}

	@Override
	public void onStop(Context context) {
		super.onStop(context);
		Prompts.clear();
	}

	@Override
	public void reject() {
		answer(RESULT_NO);
	}

	@Override
	public void acceptOnce() {
		answer(RESULT_ONCE);
	}

	@Override
	public void acceptAlways() {
		answer(RESULT_ALWAYS);
	}

	private void answer(int result) {
		Prompts.clear();
		finish(result);
	}
}

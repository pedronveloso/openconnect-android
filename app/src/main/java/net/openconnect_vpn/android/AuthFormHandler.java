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
import androidx.annotation.Nullable;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import net.openconnect_vpn.android.core.UserDialog;
import net.openconnect_vpn.android.data.LoginField;
import net.openconnect_vpn.android.data.LoginResponder;
import net.openconnect_vpn.android.data.LoginSelect;
import net.openconnect_vpn.android.data.Prompt;
import net.openconnect_vpn.android.data.Prompts;
import net.openconnect_vpn.android.data.ServerSession;
import net.openconnect_vpn.android.data.TwoStepLogin;

import org.infradead.libopenconnect.LibOpenConnect;

import android.content.Context;
import android.content.SharedPreferences;
import timber.log.Timber;

/*
 * Answers one of the server's login forms: from what was saved, or by publishing
 * it for the screen to show. While the form is up, opt.userData holds what has
 * been typed or chosen, so that it survives the screen being torn down.
 */
public class AuthFormHandler extends UserDialog implements LoginResponder {

	public static final String TAG = "OpenConnect";

	/* the field added to a username-only form, for the password asked next */
	private static final String HELD_FIELD = "held-password";
	/* the preference key the server's password form saves under */
	private static final String PASSWORD_KEY_PREF = "password_field";

	private LibOpenConnect.AuthForm mForm;
	private final TwoStepLogin mTwoStep;
	private final ServerSession mServer;

	private boolean noSave = false;
	private String formPfx;

	private int batchMode = BATCH_MODE_DISABLED;
	private boolean mAuthgroupSet;
	private boolean mAllFilled = true;

	private String mHeld;
	private Boolean mSavePassword;

	private static final int BATCH_MODE_DISABLED = 0;
	private static final int BATCH_MODE_EMPTY_ONLY = 1;
	private static final int BATCH_MODE_ENABLED = 2;
	private static final int BATCH_MODE_ABORTED = 3;

	public AuthFormHandler(@NonNull SharedPreferences prefs, @NonNull LibOpenConnect.AuthForm form, boolean authgroupSet,
			@Nullable String lastFormDigest, @NonNull TwoStepLogin twoStep, @NonNull ServerSession server) {
		super(prefs);

		mForm = form;
		mTwoStep = twoStep;
		mServer = server;
		mAuthgroupSet = authgroupSet;
		formPfx = getFormPrefix(mForm);
		noSave = getBooleanPref("disable_username_caching");

		String s = getStringPref("batch_mode");
		if (s.equals("empty_only")) {
			batchMode = BATCH_MODE_EMPTY_ONLY;
		} else if (s.equals("enabled")) {
			batchMode = BATCH_MODE_ENABLED;
		}

		// If the server is sending us the same form twice in a row, that probably
		// means there's a problem with the data we are sending back.  Either prompt
		// the user, or abort.
		if (formPfx.equals(lastFormDigest)) {
			if (batchMode == BATCH_MODE_EMPTY_ONLY) {
				batchMode = BATCH_MODE_DISABLED;
			} else if (batchMode == BATCH_MODE_ENABLED) {
				batchMode = BATCH_MODE_ABORTED;
			}
		}
	}

	@Override
	@Nullable
	protected String getStringPref(@NonNull String key) {
		return super.getStringPref(mServer.key(key));
	}

	@Override
	protected void setStringPref(@NonNull String key, @Nullable String value) {
		super.setStringPref(mServer.key(key), value);
	}

	@NonNull
	public String getFormDigest() {
		return formPfx;
	}

	private String digest(String s) {
		String out = "";
		if (s == null) {
			s = "";
		}
		try {
			MessageDigest digest = MessageDigest.getInstance("MD5");
			StringBuilder sb = new StringBuilder();
			byte d[] = digest.digest(s.getBytes("UTF-8"));
			for (byte dd : d) {
				sb.append(String.format("%02x", dd));
			}
			out = sb.toString();
		} catch (Exception e) {
			Timber.tag(TAG).e(e, "MessageDigest failed");
		}
		return out;
	}

	private String getOptDigest(LibOpenConnect.FormOpt opt) {
		StringBuilder in = new StringBuilder();

		switch (opt.type) {
		case LibOpenConnect.OC_FORM_OPT_SELECT:
			for (LibOpenConnect.FormChoice ch : opt.choices) {
				in.append(digest(ch.name));
				in.append(digest(ch.label));
			}
			/* falls through */
		case LibOpenConnect.OC_FORM_OPT_TEXT:
		case LibOpenConnect.OC_FORM_OPT_PASSWORD:
			in.append(":" + Integer.toString(opt.type) + ":");
			in.append(digest(opt.name));
			in.append(digest(opt.label));
		}
		return digest(in.toString());
	}

	private String getFormPrefix(LibOpenConnect.AuthForm form) {
		StringBuilder in = new StringBuilder();

		for (LibOpenConnect.FormOpt opt : form.opts) {
			in.append(getOptDigest(opt));
		}
		return "FORMDATA-" + digest(in.toString()) + "-";
	}

	private static boolean isIgnored(LibOpenConnect.FormOpt opt) {
		return (opt.flags & LibOpenConnect.OC_FORM_OPT_IGNORE) != 0;
	}

	private boolean savePasswordPref(String prefix) {
		return !getStringPref(prefix + "savePass").equals("false");
	}

	private void saveAndStore() {
		for (LibOpenConnect.FormOpt opt : mForm.opts) {
			if (isIgnored(opt)) {
				continue;
			}
			switch (opt.type) {
			case LibOpenConnect.OC_FORM_OPT_TEXT: {
				String s = (String)opt.userData;
				if (!noSave) {
					setStringPref(formPfx + getOptDigest(opt), s);
				}
				opt.value = s;
				break;
			}
			case LibOpenConnect.OC_FORM_OPT_PASSWORD: {
				String s = (String)opt.userData;
				if (mSavePassword != null) {
					storePassword(opt, s, mSavePassword);
				}
				opt.value = s;
				break;
			}
			case LibOpenConnect.OC_FORM_OPT_SELECT:
				String s = (String)opt.userData;
				if (s == null) {
					break;
				}
				if (!noSave) {
					setStringPref(formPfx + getOptDigest(opt), s);
					if ("group_list".equals(opt.name)) {
						setStringPref("authgroup", s);
					}
				}
				opt.value = s;
				break;
			}
		}
	}

	private void storePassword(LibOpenConnect.FormOpt opt, String password, boolean save) {
		setStringPref(formPfx + getOptDigest(opt), save ? password : "");
		setStringPref(formPfx + "savePass", save ? "true" : "false");
		if (TwoStepLogin.Companion.asksOnlyForPassword(mForm)) {
			setStringPref(PASSWORD_KEY_PREF, formPfx + getOptDigest(opt));
			setStringPref(PASSWORD_KEY_PREF + "_save", formPfx);
		}
	}

	/* Answers a password form with what was typed alongside the username. */
	private boolean useHeldPassword() {
		String password = mTwoStep.getHeldPassword();
		mTwoStep.forget();
		if (password == null || !TwoStepLogin.Companion.asksOnlyForPassword(mForm)) {
			return false;
		}
		for (LibOpenConnect.FormOpt opt : mForm.opts) {
			if (!isIgnored(opt) && opt.type == LibOpenConnect.OC_FORM_OPT_PASSWORD) {
				opt.value = password;
				if (!noSave) {
					storePassword(opt, password, mTwoStep.getHeldSave());
				}
			}
		}
		return true;
	}

	// If the user had saved a preferred authgroup, submit a NEWGROUP request before rendering the form
	public boolean setAuthgroup() {
		LibOpenConnect.FormOpt opt = mForm.authgroupOpt;
		if (opt == null) {
			return false;
		}

		String authgroup = getStringPref("authgroup");
		if (authgroup.equals("")) {
			return false;
		}

		LibOpenConnect.FormChoice selected = opt.choices.get(mForm.authgroupSelection);
		if (mAuthgroupSet || authgroup.equals(selected.name)) {
			// already good to go
			opt.value = authgroup;
			return false;
		}
		for (LibOpenConnect.FormChoice ch : opt.choices) {
			if (authgroup.equals(ch.name)) {
				opt.value = authgroup;
				return true;
			}
		}
		Timber.tag(TAG).w("saved authgroup '%s' not present in %s dropdown", authgroup, opt.name);
		return false;
	}

	@Nullable
	public Object earlyReturn() {
		if (setAuthgroup()) {
			return LibOpenConnect.OC_FORM_RESULT_NEWGROUP;
		}
		if (useHeldPassword()) {
			return LibOpenConnect.OC_FORM_RESULT_OK;
		}
		if (batchMode != BATCH_MODE_EMPTY_ONLY && batchMode != BATCH_MODE_ENABLED) {
			return null;
		}

		// do a quick pass through all prompts to see if we can fill in the
		// answers without bugging the user
		for (LibOpenConnect.FormOpt opt : mForm.opts) {
			if (isIgnored(opt)) {
				continue;
			}
			switch (opt.type) {
			case LibOpenConnect.OC_FORM_OPT_PASSWORD:
			case LibOpenConnect.OC_FORM_OPT_TEXT:
				String defval = noSave ? "" : getStringPref(formPfx + getOptDigest(opt));
				if (defval.equals("")) {
					return null;
				}
				opt.value = defval;
				break;
			case LibOpenConnect.OC_FORM_OPT_SELECT:
				if (opt.value == null) {
					return null;
				}
				break;
			}
		}
		return LibOpenConnect.OC_FORM_RESULT_OK;
	}

	/* Fills opt.userData with what each input starts out as. */
	private boolean prepare() {
		boolean hasPassword = false, hasUserOptions = false;

		for (LibOpenConnect.FormOpt opt : mForm.opts) {
			if (isIgnored(opt)) {
				continue;
			}
			switch (opt.type) {
			case LibOpenConnect.OC_FORM_OPT_PASSWORD:
				hasPassword = true;
				/* falls through */
			case LibOpenConnect.OC_FORM_OPT_TEXT:
				hasUserOptions = true;
				if (opt.userData != null) {
					break;
				}
				String defval = noSave ? "" : getStringPref(formPfx + getOptDigest(opt));
				if (defval.equals("")) {
					if (opt.value != null && !opt.value.equals("")) {
						defval = opt.value;
					} else {
						/* note that this gets remembered across redraws */
						mAllFilled = false;
					}
				}
				opt.userData = defval;
				break;
			case LibOpenConnect.OC_FORM_OPT_SELECT:
				if (opt.choices.size() == 0) {
					break;
				}
				hasUserOptions = true;
				if (opt.userData == null) {
					opt.userData = choiceName(opt, initialSelection(opt));
				}
				break;
			}
		}
		if (TwoStepLogin.Companion.asksOnlyForUsername(mForm)) {
			if (mHeld == null) {
				mHeld = "";
				if (!noSave) {
					String key = getStringPref(PASSWORD_KEY_PREF);
					String prefix = getStringPref(PASSWORD_KEY_PREF + "_save");
					if (key.equals("")) {
						key = TwoStepLogin.savedPasswordKey(mServer.signInPreferences(mPrefs));
						if (key != null) {
							prefix = key.substring(0, key.lastIndexOf('-') + 1);
						}
					}
					if (key != null) {
						mHeld = getStringPref(key);
					}
					mSavePassword = savePasswordPref(prefix);
				}
			}
		} else if (hasPassword && !noSave && mSavePassword == null) {
			mSavePassword = savePasswordPref(formPfx);
		}
		return hasUserOptions;
	}

	private int initialSelection(LibOpenConnect.FormOpt opt) {
		if (opt == mForm.authgroupOpt) {
			return mForm.authgroupSelection;
		}
		// do any servers actually use non-authgroup downdowns?
		String defval = noSave ? "" : getStringPref(formPfx + getOptDigest(opt));
		for (int i = 0; i < opt.choices.size(); i++) {
			if (opt.choices.get(i).name.equals(defval)) {
				return i;
			}
		}
		return 0;
	}

	private static String choiceName(LibOpenConnect.FormOpt opt, int index) {
		String name = opt.choices.get(index).name;
		return name != null ? name : "";
	}

	private Prompt.Login model() {
		List<LoginField> fields = new ArrayList<LoginField>();
		List<LoginSelect> selects = new ArrayList<LoginSelect>();

		for (int i = 0; i < mForm.opts.size(); i++) {
			LibOpenConnect.FormOpt opt = mForm.opts.get(i);
			if (isIgnored(opt)) {
				continue;
			}
			if (opt.type == LibOpenConnect.OC_FORM_OPT_TEXT ||
					opt.type == LibOpenConnect.OC_FORM_OPT_PASSWORD) {
				fields.add(new LoginField(String.valueOf(i), clean(opt.label), (String)opt.userData,
						opt.type == LibOpenConnect.OC_FORM_OPT_PASSWORD,
						(opt.flags & LibOpenConnect.OC_FORM_OPT_NUMERIC) != 0, clean(opt.name)));
			} else if (opt.type == LibOpenConnect.OC_FORM_OPT_SELECT && opt.choices.size() > 0) {
				List<String> labels = new ArrayList<String>();
				int selected = 0;
				for (int c = 0; c < opt.choices.size(); c++) {
					labels.add(opt.choices.get(c).label);
					if (choiceName(opt, c).equals(opt.userData)) {
						selected = c;
					}
				}
				selects.add(new LoginSelect(String.valueOf(i), clean(opt.label), labels, selected));
			}
		}
		if (mHeld != null) {
			fields.add(new LoginField(HELD_FIELD, "", mHeld, true, false, "password"));
		}
		return new Prompt.Login(getStringPref("profile_name"), fields, selects, mSavePassword,
				trimmed(mForm.banner),
				/* the message asking for the username alone would be wrong here */
				mHeld != null ? null : trimmed(mForm.message), trimmed(mForm.error), this);
	}

	/* "Username:" reads better as a field label without the colon */
	private static String clean(String s) {
		if (s == null) {
			return "";
		}
		s = s.trim();
		return s.endsWith(":") ? s.substring(0, s.length() - 1) : s;
	}

	private static String trimmed(String s) {
		return s == null || s.trim().isEmpty() ? null : s.trim();
	}

	@Override
	public void onStart(@NonNull Context context) {
		super.onStart(context);

		boolean hasUserOptions = prepare();

		if (batchMode == BATCH_MODE_ABORTED) {
			finish(LibOpenConnect.OC_FORM_RESULT_CANCELLED);
			return;
		}

		if ((batchMode == BATCH_MODE_EMPTY_ONLY && mAllFilled) ||
			batchMode == BATCH_MODE_ENABLED || !hasUserOptions) {
			saveAndStore();
			finish(LibOpenConnect.OC_FORM_RESULT_OK);
			return;
		}

		Prompts.show(model());
	}

	@Override
	public void onStop(@NonNull Context context) {
		super.onStop(context);
		/*
		 * The form stays on screen. A password manager opens its own window over the
		 * app and then fills the boxes it saw before, so they must not be made anew.
		 */
	}

	@Override
	public void edit(@NonNull String id, @NonNull String value) {
		if (HELD_FIELD.equals(id)) {
			mHeld = value;
		} else {
			mForm.opts.get(Integer.parseInt(id)).userData = value;
		}
		/* so the text is still there if the field is drawn again */
		Prompts.show(model());
	}

	@Override
	public void choose(@NonNull String id, int index) {
		LibOpenConnect.FormOpt opt = mForm.opts.get(Integer.parseInt(id));
		String name = choiceName(opt, index);
		if (name.equals(opt.userData)) {
			return;
		}
		opt.userData = name;
		if (opt == mForm.authgroupOpt) {
			/* another group may have a different form */
			opt.value = name;
			answer(LibOpenConnect.OC_FORM_RESULT_NEWGROUP);
		} else {
			Prompts.show(model());
		}
	}

	@Override
	public void setSavePassword(boolean save) {
		mSavePassword = save;
		Prompts.show(model());
	}

	@Override
	public void submit() {
		saveAndStore();
		if (mHeld != null && !mHeld.isEmpty()) {
			mTwoStep.hold(mHeld, mSavePassword != null && mSavePassword);
		}
		answer(LibOpenConnect.OC_FORM_RESULT_OK);
	}

	@Override
	public void cancel() {
		answer(LibOpenConnect.OC_FORM_RESULT_CANCELLED);
	}

	private void answer(int result) {
		Prompts.clear();
		finish(result);
	}
}

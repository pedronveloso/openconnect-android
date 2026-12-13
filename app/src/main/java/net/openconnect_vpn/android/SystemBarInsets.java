package net.openconnect_vpn.android;

import android.app.Activity;
import android.graphics.Insets;
import android.view.View;
import android.view.WindowInsets;

/*
 * Android 15+ draws every window edge to edge. Pad the content view so that it
 * is not covered by the system bars, a display cutout or the keyboard.
 */
public final class SystemBarInsets {

	private SystemBarInsets() {
	}

	public static void apply(Activity activity) {
		View content = activity.findViewById(android.R.id.content);
		content.setOnApplyWindowInsetsListener((view, insets) -> {
			Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
					| WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
			view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
			return WindowInsets.CONSUMED;
		});
	}
}

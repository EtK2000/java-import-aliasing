package com.etk2000.jia.androidconsumer.manual;

import android.content.Context;
import android.view.View;

import com.etk2000.jia.Import;

/**
 * Manual IDE check for quick documentation (F1 / Ctrl-Q, or hover) on aliases of Android SDK classes. Open in the
 * Android Studio sandbox ({@code ./gradlew runAndroidStudioPlugin}) and invoke it on each alias: it should show the
 * same docs as the control below it, never a {@code class AndroidR extends android.R} header.
 */
@Import(type = android.R.class, as = "AndroidR")
@Import(type = android.view.View.class, as = "AView")

@SuppressWarnings("unused")
public class SdkDocumentationSamples {

	// 1. type → android.R
	AndroidR aliasR;
	// control
	android.R controlR;

	void cases(Context context) {
		// 2. constructor, caret on the class name → R()
		Object aliasConstructed = new AndroidR();
		// control
		Object controlConstructed = new android.R();

		// 3. constructor with a parameter → View(Context)
		Object aliasView = new AView(context);
		// control
		Object controlView = new View(context);

		// 4. completion: put the caret right after "AV" and press ⌃Space / Ctrl-Space. The AView item reads
		//    "android.view" like View's, and quick documentation on it, with the item selected, shows View
		Object completed = new AView(context);
	}
}

package com.etk2000.jia.androidconsumer.manual;

import android.app.NotificationChannel;
import android.content.Context;
import android.graphics.Color;
import android.view.View;

import com.etk2000.jia.Import;

import java.util.function.Function;

/**
 * Manual IDE check for Android lint's API-level check (NewApi) through an alias. minSdk is 24 and
 * {@code NotificationChannel} and {@code Color.valueOf} need API 26. Open in the Android Studio sandbox
 * ({@code ./gradlew runAndroidStudioPlugin}): each alias line must be flagged exactly like the control below it.
 */
@Import(type = android.app.NotificationChannel.class, as = "Channel")
@Import(type = android.graphics.Color.class, as = "AColor")
@Import(type = android.view.View.class, as = "AView")

@SuppressWarnings("unused")
public class ApiLevelSamples {

	void cases(Context context, Object o) {
		// 1. constructor → "Call requires API level 26" and, on the 3, "Must be one of: NotificationManager.IMPORTANCE_..."
		//    Known gap: only the second is flagged through the alias
		Object aliasChannel = new Channel("id", "name", 3);
		// control
		Object controlChannel = new NotificationChannel("id", "name", 3);

		// 2. static method added in API 26 to an older class → "Call requires API level 26"
		Object aliasColor = AColor.valueOf(0);
		// control
		Object controlColor = Color.valueOf(0);

		// 3. instance method on an alias-typed variable → "Call requires API level 26" on the class it's called on
		Channel aliasTyped = null;
		aliasTyped.setDescription("d");
		// control
		NotificationChannel controlTyped = null;
		controlTyped.setDescription("d");

		// 4. method reference → "Method reference requires API level 26"
		Function<Integer, ?> aliasReference = AColor::valueOf;
		// control
		Function<Integer, ?> controlReference = Color::valueOf;

		// 5. class literal, cast and instanceof → "Class requires API level 26"
		//    Known gap: not flagged through the alias
		Object aliasLiteral = Channel.class;
		Object aliasCast = (Channel) o;
		boolean aliasCheck = o instanceof Channel;
		// control
		Object controlLiteral = NotificationChannel.class;
		Object controlCast = (NotificationChannel) o;
		boolean controlCheck = o instanceof NotificationChannel;

		// 6. a class available at minSdk → nothing flagged
		Object aliasView = new AView(context);
		// control
		Object controlView = new View(context);
	}
}

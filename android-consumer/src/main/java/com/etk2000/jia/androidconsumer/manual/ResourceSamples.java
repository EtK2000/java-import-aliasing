package com.etk2000.jia.androidconsumer.manual;

import com.etk2000.jia.Import;
import com.etk2000.jia.androidconsumer.R;

/**
 * Manual IDE check for resources reached through an alias of an {@code R} class. Open in the Android Studio sandbox
 * ({@code ./gradlew runAndroidStudioPlugin}): nothing here is red, and on each alias's resource, quick documentation
 * (F1 / Ctrl-Q) and go to declaration (⌘B / Ctrl-B) behave as on the control below it. Values are checked at runtime by
 * {@code ResourceAliasTest}.
 */
@Import(type = R.class, as = "AppR")
@Import(type = R.string.class, as = "AppStrings")
@Import(type = android.R.class, as = "AndroidR")

@SuppressWarnings("unused")
public class ResourceSamples {

	// 1. the app's own R → the "android-consumer" string, declaration in res/values/strings.xml
	int aliasAppName = AppR.string.app_name;
	// control
	int controlAppName = R.string.app_name;

	// 2. an alias of a nested R class → same as 1
	int nestedAppName = AppStrings.app_name;

	// 3. the platform's R → the SDK's "OK" string
	int aliasOk = AndroidR.string.ok;
	// control
	int controlOk = android.R.string.ok;
}

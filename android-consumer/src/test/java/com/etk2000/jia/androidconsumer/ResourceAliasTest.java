package com.etk2000.jia.androidconsumer;

import com.etk2000.jia.Import;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

@Import(type = R.class, as = "AppR")
@Import(type = R.string.class, as = "AppStrings")
@Import(type = android.R.class, as = "AndroidR")
@Import(type = android.R.string.class, as = "AndroidStrings")
class ResourceAliasTest {

	@Test
	void appResourceThroughAppRAlias() {
		assertEquals(R.string.app_name, AppR.string.app_name);
	}

	@Test
	void appResourceThroughNestedAlias() {
		assertEquals(R.string.app_name, AppStrings.app_name);
	}

	@Test
	void appResourceClassLiteralThroughAppRAlias() {
		assertSame(R.string.class, AppR.string.class);
	}

	@Test
	void platformResourceThroughAndroidRAlias() {
		assertEquals(android.R.string.ok, AndroidR.string.ok);
	}

	@Test
	void platformResourceThroughNestedAlias() {
		assertEquals(android.R.string.ok, AndroidStrings.ok);
	}
}

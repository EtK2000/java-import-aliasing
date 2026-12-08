package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.color;
import static com.etk2000.jia.javac.AliasBytecode.point;
import static com.etk2000.jia.javac.AliasBytecode.sample;
import static com.etk2000.jia.javac.AliasFixture.MARKER;

import org.junit.jupiter.api.Test;

class AliasBytecodeTargetKindTest {

	@Test
	void classTarget() {
		assertSameBytecode(sample().alias("JDate", "java.util.Date").body("public JDate f;"));
	}

	@Test
	void interfaceTarget() {
		assertSameBytecode(sample().alias("JRun", "java.lang.Runnable").body("public JRun f;"));
	}

	@Test
	void enumTarget() {
		assertSameBytecode(color().body("public Col f;"));
	}

	@Test
	void recordTarget() {
		assertSameBytecode(point().body("public RP f;"));
	}

	@Test
	void annotationTypeTargetUsedAsPlainType() {
		assertSameBytecode(sample()
				.alias("Mk", "pkg.Marker")
				.source("pkg.Marker", MARKER)
				.body("public Mk f;"));
	}

	@Test
	void nestedClassTarget() {
		assertSameBytecode(sample()
				.alias("ME", "java.util.Map.Entry")
				.body("public ME<String, String> f;"));
	}

	@Test
	void genericClassTargetUsedRaw() {
		assertSameBytecode(sample().alias("AL", "java.util.ArrayList").body("public AL f;"));
	}
}

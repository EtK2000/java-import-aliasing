package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;

import org.junit.jupiter.api.Test;

class AliasBytecodeClassHeaderTest {

	@Test
	void extendsClause() {
		assertSameBytecode(date().header("public class Fixture extends JDate"));
	}

	@Test
	void implementsClause() {
		assertSameBytecode(sample()
				.alias("JRun", "java.lang.Runnable")
				.header("public class Fixture implements JRun")
				.body("public void run() {}"));
	}

	@Test
	void implementsGenericClause() {
		assertSameBytecode(date()
				.header("public class Fixture implements Comparable<JDate>")
				.body("public int compareTo(java.util.Date o) { return 0; }"));
	}

	@Test
	void classTypeParameterBound() {
		assertSameBytecode(date().header("public class Fixture<T extends JDate>").body("public T t;"));
	}

	@Test
	void classTypeParameterIntersectionBound() {
		assertSameBytecode(date()
				.header("public class Fixture<T extends JDate & java.io.Serializable>")
				.body("public T t;"));
	}

	@Test
	void methodTypeParameterBound() {
		assertSameBytecode(date().body("public <T extends JDate> void m(T t) {}"));
	}

	@Test
	void throwsClause() {
		assertSameBytecode(sample().alias("JEx", "java.io.IOException").body("public void m() throws JEx {}"));
	}

	@Test
	void throwsClauseWithTwoAliases() {
		assertSameBytecode(sample()
				.alias("JEx", "java.io.IOException")
				.alias("JRt", "java.lang.RuntimeException")
				.body("public void m() throws JEx, JRt {}"));
	}

	@Test
	void constructorThrowsClause() {
		assertSameBytecode(sample()
				.alias("JEx", "java.io.IOException")
				.body("public Fixture() throws JEx {}"));
	}

	@Test
	void sealedClassPermitsAlias() {
		assertSameBytecode(sample()
				.alias("SubAlias", "com.example.fixture.Sub")
				.source("com.example.fixture.Sub", "package com.example.fixture; public final class Sub extends Fixture {}")
				.header("public sealed class Fixture permits SubAlias"));
	}

	@Test
	void sealedInterfacePermitsAlias() {
		assertSameBytecode(sample()
				.alias("SubAlias", "com.example.fixture.Sub")
				.source("com.example.fixture.Sub", "package com.example.fixture; public final class Sub implements Fixture {}")
				.header("public sealed interface Fixture permits SubAlias"));
	}
}

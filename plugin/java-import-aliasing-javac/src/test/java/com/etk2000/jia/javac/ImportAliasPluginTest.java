package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;
import java.util.Map;

class ImportAliasPluginTest {

	private static String fixture(String body) {
		return """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "JDate")
				public class Fixture {
				%s
				}
				""".formatted(body);
	}

	private static Object invoke(Class<?> type, String method, Class<?>[] params, Object... args) throws Exception {
		Object instance = type.getDeclaredConstructor().newInstance();
		return type.getMethod(method, params).invoke(instance, args);
	}

	@Test
	void fieldTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public JDate f;"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void methodReturnTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public JDate now() { return new JDate(); }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getMethod("now").getReturnType());
	}

	@Test
	void parameterTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public long t(JDate d) { return d.getTime(); }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getMethod("t", java.util.Date.class).getParameterTypes()[0]);
	}

	@Test
	void localVariableTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				fixture("public long m() { JDate x = new JDate(0L); return x.getTime(); }"));
		assertTrue(result.success(), result::errors);
		assertEquals(0L, invoke(result.load(NAME), "m", new Class[0]));
	}

	@Test
	void genericTypeArgumentIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public java.util.List<JDate> g;"));
		assertTrue(result.success(), result::errors);
		ParameterizedType type = (ParameterizedType) result.load(NAME).getDeclaredField("g").getGenericType();
		assertSame(java.util.Date.class, type.getActualTypeArguments()[0]);
	}

	@Test
	void objectCreationIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public Object n() { return new JDate(); }"));
		assertTrue(result.success(), result::errors);
		assertInstanceOf(java.util.Date.class, invoke(result.load(NAME), "n", new Class[0]));
	}

	@Test
	void castTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public long c(Object o) { return ((JDate) o).getTime(); }"));
		assertTrue(result.success(), result::errors);
		assertEquals(5L, invoke(result.load(NAME), "c", new Class[]{Object.class}, new java.util.Date(5L)));
	}

	@Test
	void classLiteralIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public Class<?> cl() { return JDate.class; }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, invoke(result.load(NAME), "cl", new Class[0]));
	}

	@Test
	void arrayTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public JDate[] a() { return new JDate[0]; }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date[].class, result.load(NAME).getMethod("a").getReturnType());
	}

	@Test
	void extendsClauseIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "JDate")
				public class Fixture extends JDate {}
				""");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getSuperclass());
	}

	@Test
	void implementsClauseIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.lang.Runnable.class, as = "JRun")
				public class Fixture implements JRun {
				    public void run() {}
				}
				""");
		assertTrue(result.success(), result::errors);
		assertTrue(Runnable.class.isAssignableFrom(result.load(NAME)));
	}

	@Test
	void throwsClauseIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.io.IOException.class, as = "JEx")
				public class Fixture {
				    public void f() throws JEx {}
				}
				""");
		assertTrue(result.success(), result::errors);
		assertSame(java.io.IOException.class, result.load(NAME).getMethod("f").getExceptionTypes()[0]);
	}

	@Test
	void classTypeParameterBoundIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "JDate")
				public class Fixture<T extends JDate> {}
				""");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getTypeParameters()[0].getBounds()[0]);
	}

	@Test
	void methodTypeParameterBoundIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public <T extends JDate> void m(T t) {}"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class,
				result.load(NAME).getMethod("m", java.util.Date.class).getTypeParameters()[0].getBounds()[0]);
	}

	@Test
	void instanceofIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				fixture("public boolean f(Object o) { return o instanceof JDate; }"));
		assertTrue(result.success(), result::errors);
		Class<?> type = result.load(NAME);
		assertTrue((boolean) invoke(type, "f", new Class[]{Object.class}, new java.util.Date()));
		assertFalse((boolean) invoke(type, "f", new Class[]{Object.class}, "x"));
	}

	@Test
	void instanceofPatternIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				fixture("public boolean f(Object o) { return o instanceof JDate d && d.getTime() >= 0L; }"));
		assertTrue(result.success(), result::errors);
		assertTrue((boolean) invoke(result.load(NAME), "f", new Class[]{Object.class}, new java.util.Date(1L)));
	}

	@Test
	void explicitMethodTypeArgumentIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				fixture("public java.util.List<java.util.Date> m() { return java.util.Collections.<JDate>emptyList(); }"));
		assertTrue(result.success(), result::errors);
	}

	@Test
	void multiCatchUnionIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.io.IOException.class, as = "JIO")
				@com.etk2000.jia.Import(type = java.lang.RuntimeException.class, as = "JRE")
				public class Fixture {
				    public void f() {
				        try { g(); }
				        catch (JIO | JRE e) {}
				    }
				    void g() throws java.io.IOException {}
				}
				""");
		assertTrue(result.success(), result::errors);
	}

	@Test
	void nonTypePositionsNotRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public String s() { return \"JDate\"; }"));
		assertTrue(result.success(), result::errors);
		assertEquals("JDate", invoke(result.load(NAME), "s", new Class[0]));
	}

	@Test
	void nestedClassInheritsOuterAlias() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, fixture("public static class In { public JDate f; }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME + "$In").getDeclaredField("f").getType());
	}

	@Test
	void nestedClassOverridesAlias() throws Exception {
		String source = """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "D")
				public class Fixture {
				    public D outer;
				    @com.etk2000.jia.Import(type = java.sql.Date.class, as = "D")
				    public static class In { public D inner; }
				}
				""";
		AliasCompiler.Result result = AliasCompiler.compile(NAME, source);
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("outer").getType());
		assertSame(java.sql.Date.class, result.load(NAME + "$In").getDeclaredField("inner").getType());
	}

	@Test
	void aliasDoesNotLeakToSibling() {
		String source = """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "JDate")
				class A { JDate f; }
				class B { JDate f; }
				""";
		AliasCompiler.Result result = AliasCompiler.compile(Map.of("com.example.fixture.A", source), true);
		assertFalse(result.success(), "sibling B must not see A's alias");
		assertTrue(result.hasErrorContaining("JDate"), result::errors);
	}

	@Test
	void duplicateAliasIsError() {
		String source = """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "X")
				@com.etk2000.jia.Import(type = java.sql.Date.class, as = "X")
				class Fixture {}
				""";
		AliasCompiler.Result result = AliasCompiler.compile(NAME, source);
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("Duplicate alias 'X': more than one @Import on this class declares it"), result::errors);
	}

	@Test
	void invalidAliasIdentifierIsError() {
		AliasCompiler.Result numeric = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "1bad")
				class Fixture {}
				""");
		assertFalse(numeric.success());
		assertTrue(numeric.hasErrorContaining("@Import 'as' must be a valid Java identifier, not '1bad'"), numeric::errors);

		AliasCompiler.Result empty = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "")
				class Fixture {}
				""");
		assertFalse(empty.success());
		assertTrue(empty.hasErrorContaining("@Import 'as' must be a valid Java identifier, not ''"), empty::errors);
	}

	@Test
	void missingTypeReferenceIsError() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(as = "JDate")
				class Fixture {}
				""");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("@Import is missing 'type = SomeType.class'"), result::errors);
	}

	@Test
	void missingAsIsError() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = java.util.Date.class)
				class Fixture {}
				""");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("@Import is missing 'as'"), result::errors);
	}

	@Test
	void primitiveTypeIsError() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = int.class, as = "I")
				class Fixture {}
				""");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(
				"@Import 'type' must be a class, interface, enum, record or annotation, not 'int'"), result::errors);
	}

	@Test
	void arrayTypeIsError() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				@com.etk2000.jia.Import(type = String[].class, as = "Strings")
				class Fixture {}
				""");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(
				"@Import 'type' must be a class, interface, enum, record or annotation, not 'String[]'"), result::errors);
	}

	private static final String DECL_APPLICABLE =
			"{ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE}";
	private static final String TYPE_USE_ONLY = "ElementType.TYPE_USE";

	private static String annotatedFixture(String target, String body) {
		return """
				package com.example.fixture;
				import java.lang.annotation.ElementType;
				import java.lang.annotation.Target;
				@Target(%s)
				@interface NonNull {}
				@com.etk2000.jia.Import(type = java.util.Date.class, as = "JDate")
				public class Fixture {
				%s
				}
				""".formatted(target, body);
	}

	@Test
	void declApplicableAnnotationOnAliasFieldIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, annotatedFixture(DECL_APPLICABLE, "public @NonNull JDate f;"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void declApplicableAnnotationOnAliasParameterIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				annotatedFixture(DECL_APPLICABLE, "public long p(@NonNull JDate d) { return d.getTime(); }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getMethod("p", java.util.Date.class).getParameterTypes()[0]);
	}

	@Test
	void declApplicableAnnotationOnAliasReturnTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				annotatedFixture(DECL_APPLICABLE, "public @NonNull JDate r() { return null; }"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getMethod("r").getReturnType());
	}

	@Test
	void declApplicableAnnotationOnAliasArrayFieldIsRewritten() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, annotatedFixture(DECL_APPLICABLE, "public @NonNull JDate[] a;"));
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date[].class, result.load(NAME).getDeclaredField("a").getType());
	}

	@Test
	void typeUseOnlyAnnotationOnAliasIsUnsupported() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, annotatedFixture(TYPE_USE_ONLY, "public @NonNull JDate f;"));
		assertFalse(result.success());
		assertFalse(result.hasErrorContaining("JDate"), result::errors);
	}

	@Test
	void annotationOnAliasInGenericArgumentIsUnsupported() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME,
				annotatedFixture(DECL_APPLICABLE, "public java.util.List<@NonNull JDate> g;"));
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("JDate"), result::errors);
	}

	@Test
	void typeUseAnnotationOnQualifiedSimpleNameCompiles() throws Exception {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				import java.lang.annotation.ElementType;
				import java.lang.annotation.Target;
				@Target(ElementType.TYPE_USE)
				@interface NonNull {}
				public class Fixture {
				    public java.util.@NonNull Date f;
				}
				""");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void typeUseAnnotationBeforePackageQualifierIsRejected() {
		AliasCompiler.Result result = AliasCompiler.compile(NAME, """
				package com.example.fixture;
				import java.lang.annotation.ElementType;
				import java.lang.annotation.Target;
				@Target(ElementType.TYPE_USE)
				@interface NonNull {}
				public class Fixture {
				    public @NonNull java.util.Date f;
				}
				""");
		assertFalse(result.success());
	}

	@Test
	void aliasIsFictitiousWithoutPlugin() {
		AliasCompiler.Result result = AliasCompiler.compile(Map.of(NAME, fixture("public JDate f;")), false);
		assertFalse(result.success(), "JDate must be unresolved without the plugin");
		assertTrue(result.hasErrorContaining("JDate"), result::errors);
	}
}

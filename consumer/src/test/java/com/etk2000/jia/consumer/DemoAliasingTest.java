package com.etk2000.jia.consumer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class DemoAliasingTest {
	@Test
	void demoReturnTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredMethod("now").getReturnType());
	}

	@Test
	void demoFieldTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredField("createdAt").getType());
	}

	@Test
	void demoParameterTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredMethod("epochOf", Date.class).getParameterTypes()[0]);
	}

	@Test
	void demoNewInstanceIsDate() {
		assertInstanceOf(Date.class, new Demo().now());
	}

	@Test
	void demoClassLiteralIsDate() {
		assertSame(Date.class, new Demo().aliasClass());
	}

	@Test
	void demoStringLiteralPreserved() {
		assertEquals("JDate", new Demo().label());
	}

	@Test
	void demoExtendsClauseIsDate() {
		assertSame(Date.class, Demo.Timestamped.class.getSuperclass());
	}

	@Test
	void demoImplementsClauseIsRunnable() {
		assertTrue(Runnable.class.isAssignableFrom(Demo.Task.class));
	}

	@Test
	void demoThrowsClauseIsIOException() throws Exception {
		assertSame(IOException.class, Demo.class.getDeclaredMethod("mayThrow", boolean.class).getExceptionTypes()[0]);
	}

	@Test
	void demoMethodTypeParameterBoundIsDate() throws Exception {
		assertSame(Date.class,
				Demo.class.getDeclaredMethod("timeOf", Date.class).getTypeParameters()[0].getBounds()[0]);
	}

	@Test
	void demoInstanceofIsRewritten() {
		Demo demo = new Demo();
		assertTrue(demo.isDate(new Date()));
		assertFalse(demo.isDate("not a date"));
	}

	@Test
	void demoInstanceofPatternIsRewritten() {
		assertEquals(0L, new Demo().timeIfDate(new Date(0L)));
		assertEquals(-1L, new Demo().timeIfDate("not a date"));
	}

	@Test
	void demoNullableAnnotatedFieldTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredField("nullableField").getType());
	}

	@Test
	void demoNullableAnnotatedParameterTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredMethod("nullableParam", Date.class).getParameterTypes()[0]);
	}

	@Test
	void demoNullableAnnotatedReturnTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredMethod("nullableReturn").getReturnType());
	}

	@Test
	void demoNullableAnnotatedArrayReturnTypeIsDate() throws Exception {
		assertSame(Date[].class, Demo.class.getDeclaredMethod("nullableArray").getReturnType());
	}

	@Test
	void demoWeirdButValidPlacementTypeIsDate() throws Exception {
		assertSame(Date.class, Demo.class.getDeclaredField("weirdButValidPlacement").getType());
	}

	@Test
	void demoConstructorReferenceMakesDate() {
		assertInstanceOf(Date.class, new Demo().constructorRef().get());
	}

	@Test
	void demoUnboundMethodReferenceTakesDate() {
		assertEquals(7L, new Demo().unboundRef().apply(new Date(7L)));
	}

	@Test
	void demoArrayConstructorReferenceMakesDateArray() {
		assertSame(Date[].class, new Demo().arrayCtorRef().apply(0).getClass());
	}

	@Test
	void demoIntersectionCastTargetsDate() {
		Date date = new Date(3L);
		assertSame(date, new Demo().asSerializable(date));
	}

	@Test
	void demoPermitsClauseNamesTheTarget() {
		assertArrayEquals(new Class<?>[]{Demo.Circle.class}, Demo.Shape.class.getPermittedSubclasses());
	}

	@Test
	void demoBracelessImportsContainerRewrites() throws Exception {
		assertSame(Date.class, Demo.BracelessContainer.class.getDeclaredMethod("stamp").getReturnType());
	}
}

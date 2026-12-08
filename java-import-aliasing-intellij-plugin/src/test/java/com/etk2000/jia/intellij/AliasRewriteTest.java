package com.etk2000.jia.intellij;

import com.intellij.psi.PsiElement;
import com.intellij.testFramework.utils.parameterInfo.MockParameterInfoUIContext;

import junit.framework.TestCase;

import java.awt.Color;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class AliasRewriteTest extends TestCase {

	private static final Map<String, String> JDATE = Map.of("JDate", "Date");
	private static final Map<String, String> GROW = Map.of("D", "LongDate");
	private static final Map<String, String> TWO = Map.of("JDate", "Date", "JList", "List");

	public void testRewriteNoAlias() {
		AliasRewrite rewrite = AliasRewrite.of("int a", JDATE);
		assertFalse(rewrite.isChanged());
		assertEquals("int a", rewrite.text());
	}

	public void testRewriteSingle() {
		AliasRewrite rewrite = AliasRewrite.of("JDate d", JDATE);
		assertTrue(rewrite.isChanged());
		assertEquals("Date d", rewrite.text());
	}

	public void testRewriteRepeated() {
		assertEquals("Date a, Date b", AliasRewrite.of("JDate a, JDate b", JDATE).text());
	}

	public void testRewriteMultipleAliases() {
		assertEquals("Date d, List l", AliasRewrite.of("JDate d, JList l", TWO).text());
	}

	public void testRewriteWordBoundary() {
		assertEquals("MyJDate x, JDateX y, Date z", AliasRewrite.of("MyJDate x, JDateX y, JDate z", JDATE).text());
	}

	public void testRewriteGrow() {
		assertEquals("LongDate d", AliasRewrite.of("D d", GROW).text());
	}

	public void testRewriteStripsHostQualifier() {
		Map<String, String> qualified = Map.of("Host.JEx", "IOException", "JEx", "IOException");
		assertEquals("IOException e", AliasRewrite.of("Host.JEx e", qualified).text());
		assertEquals("bare alias still rewrites", "IOException e", AliasRewrite.of("JEx e", qualified).text());
	}

	public void testMapOffsetAliasBeforeHighlight() {
		AliasRewrite rewrite = AliasRewrite.of("JDate a, int b", JDATE);
		assertEquals("Date a, int b", rewrite.text());
		assertEquals(8, rewrite.mapOffset(9));
		assertEquals(13, rewrite.mapOffset(14));
	}

	public void testMapOffsetAliasIsHighlight() {
		AliasRewrite rewrite = AliasRewrite.of("JDate a", JDATE);
		assertEquals("Date a", rewrite.text());
		assertEquals(0, rewrite.mapOffset(0));
		assertEquals(6, rewrite.mapOffset(7));
	}

	public void testMapOffsetAliasAfterHighlight() {
		AliasRewrite rewrite = AliasRewrite.of("int a, JDate b", JDATE);
		assertEquals("int a, Date b", rewrite.text());
		assertEquals(0, rewrite.mapOffset(0));
		assertEquals(5, rewrite.mapOffset(5));
	}

	public void testMapOffsetGrowBeforeHighlight() {
		AliasRewrite rewrite = AliasRewrite.of("D a, int b", GROW);
		assertEquals("LongDate a, int b", rewrite.text());
		assertEquals(12, rewrite.mapOffset(5));
		assertEquals(17, rewrite.mapOffset(10));
	}

	public void testMapOffsetCumulativeDelta() {
		AliasRewrite rewrite = AliasRewrite.of("JDate a, JList b, int c", TWO);
		assertEquals("Date a, List b, int c", rewrite.text());
		assertEquals(16, rewrite.mapOffset(18));
		assertEquals(21, rewrite.mapOffset(23));
	}

	public void testMapOffsetInteriorClamp() {
		AliasRewrite rewrite = AliasRewrite.of("JDate", JDATE);
		assertEquals("Date", rewrite.text());
		assertEquals(3, rewrite.mapOffset(3));
		assertEquals(4, rewrite.mapOffset(5));
	}

	private static MockParameterInfoUIContext<PsiElement> mock() {
		return new MockParameterInfoUIContext<>(null);
	}

	public void testContextFlatRewritesTextAndOffsets() {
		MockParameterInfoUIContext<PsiElement> downstream = mock();
		new RewritingUIContext(downstream, JDATE)
				.setupUIComponentPresentation("JDate a, int b", 9, 14, false, false, false, null);
		assertEquals("Date a, int b", downstream.getText());
		assertEquals(8, downstream.getHighlightStart());
		assertEquals(13, downstream.getHighlightEnd());
	}

	public void testContextFlatPreservesFlags() {
		MockParameterInfoUIContext<PsiElement> downstream = mock();
		new RewritingUIContext(downstream, JDATE)
				.setupUIComponentPresentation("JDate a", 0, 7, true, true, true, Color.RED);
		assertEquals("Date a", downstream.getText());
		assertTrue(downstream.isTextDisabled());
		assertTrue(downstream.isTextStrikeout());
		assertTrue(downstream.isTextDisabledBeforeHighlight());
		assertSame(Color.RED, downstream.getTextBackground());
	}

	public void testContextRawRewritesHtml() {
		MockParameterInfoUIContext<PsiElement> downstream = mock();
		new RewritingUIContext(downstream, JDATE).setupRawUIComponentPresentation("<html>JDate <b>a</b></html>");
		assertTrue("the raw HTML form is the single-overload path", downstream.isTextRaw());
		assertEquals("<html>Date <b>a</b></html>", downstream.getText());
	}

	public void testContextNoAliasPassthrough() {
		MockParameterInfoUIContext<PsiElement> downstream = mock();
		new RewritingUIContext(downstream, JDATE)
				.setupUIComponentPresentation("int a, String b", 0, 5, false, false, false, null);
		assertEquals("int a, String b", downstream.getText());
		assertEquals(0, downstream.getHighlightStart());
		assertEquals(5, downstream.getHighlightEnd());
	}

	public void testContextForwardsQueries() {
		MockParameterInfoUIContext<PsiElement> downstream = mock();
		downstream.setCurrentParameterIndex(7);
		RewritingUIContext context = new RewritingUIContext(downstream, JDATE);
		assertEquals(7, context.getCurrentParameterIndex());
		assertFalse(context.isSingleParameterInfo());
		assertFalse(context.isSingleOverload());
		context.setUIComponentEnabled(true);
		assertTrue(context.isUIComponentEnabled());
	}

	private static Function<String, Boolean> states(Object... idThenState) {
		Map<String, Boolean> map = new HashMap<>();
		for (int i = 0; i < idThenState.length; i += 2) {
			map.put((String) idThenState[i], (Boolean) idThenState[i + 1]);
		}
		return map::get;
	}

	public void testInlayDuplicationBothEnabled() {
		List<AliasInlayDuplicationNotifier.Surface> dup = AliasInlayDuplicationNotifier
				.duplicatedSurfaces(states("jia.implicit.types", true, "java.implicit.types", true));
		assertEquals(1, dup.size());
		assertEquals("java.implicit.types", dup.get(0).builtinProviderId());
	}

	public void testInlayNoDuplicationWhenOursDisabled() {
		assertTrue(AliasInlayDuplicationNotifier.duplicatedSurfaces(states("java.implicit.types", true)).isEmpty());
	}

	public void testInlayNoDuplicationWhenBuiltinDisabled() {
		assertTrue(AliasInlayDuplicationNotifier
				.duplicatedSurfaces(states("jia.implicit.types", true, "java.implicit.types", false)).isEmpty());
	}

	public void testInlayDuplicationUsesBuiltinDefaultOn() {
		List<AliasInlayDuplicationNotifier.Surface> dup = AliasInlayDuplicationNotifier
				.duplicatedSurfaces(states("jia.implicit.lambdaParameter", true));
		assertEquals(1, dup.size());
		assertEquals("java.implicit.lambdaParameter", dup.get(0).builtinProviderId());
	}

	public void testInlayNoDuplicationWhenBuiltinDefaultOff() {
		assertTrue(AliasInlayDuplicationNotifier.duplicatedSurfaces(states("jia.implicit.types", true)).isEmpty());
	}

	private static final Object[] TYPES = { "jia.implicit.types", true, "java.implicit.types", true };
	private static final Object[] CHAINS = { "jia.method.chains", true, "java.method.chains", true };

	private static List<AliasInlayDuplicationNotifier.Surface> dup(Object... idThenState) {
		return AliasInlayDuplicationNotifier.duplicatedSurfaces(states(idThenState));
	}

	private static Object[] merge(Object[] a, Object[] b) {
		Object[] both = new Object[a.length + b.length];
		System.arraycopy(a, 0, both, 0, a.length);
		System.arraycopy(b, 0, both, a.length, b.length);
		return both;
	}

	private static Set<String> aliasIds(List<AliasInlayDuplicationNotifier.Surface> surfaces) {
		return surfaces.stream().map(AliasInlayDuplicationNotifier.Surface::aliasProviderId).collect(Collectors.toSet());
	}

	public void testNotifiedStateFirstDuplicateIsOffered() {
		AliasInlayDuplicationNotifier.NotifiedState state = new AliasInlayDuplicationNotifier.NotifiedState();
		assertEquals(Set.of("jia.implicit.types"), aliasIds(state.diffAndCommit(dup(TYPES))));
	}

	public void testNotifiedStateUnchangedDuplicateIsSilent() {
		AliasInlayDuplicationNotifier.NotifiedState state = new AliasInlayDuplicationNotifier.NotifiedState();
		state.diffAndCommit(dup(TYPES));
		assertTrue("an unrelated re-check with the same duplicate must not re-offer", state.diffAndCommit(dup(TYPES)).isEmpty());
	}

	public void testNotifiedStateOnlyTheNewSurfaceIsOffered() {
		AliasInlayDuplicationNotifier.NotifiedState state = new AliasInlayDuplicationNotifier.NotifiedState();
		state.diffAndCommit(dup(TYPES));
		assertEquals(Set.of("jia.method.chains"), aliasIds(state.diffAndCommit(dup(merge(TYPES, CHAINS)))));
	}

	public void testNotifiedStateResolvedDuplicateIsReoffered() {
		AliasInlayDuplicationNotifier.NotifiedState state = new AliasInlayDuplicationNotifier.NotifiedState();
		state.diffAndCommit(dup(TYPES));
		assertTrue("resolving the duplicate clears it and offers nothing", state.diffAndCommit(dup()).isEmpty());
		assertEquals("re-creating the duplicate offers it again", Set.of("jia.implicit.types"), aliasIds(state.diffAndCommit(dup(TYPES))));
	}

	public void testNotifiedStatePartialResolveReoffersOnlyTheReturningSurface() {
		AliasInlayDuplicationNotifier.NotifiedState state = new AliasInlayDuplicationNotifier.NotifiedState();
		state.diffAndCommit(dup(merge(TYPES, CHAINS)));
		assertTrue(state.diffAndCommit(dup(TYPES)).isEmpty());
		assertEquals(Set.of("jia.method.chains"), aliasIds(state.diffAndCommit(dup(merge(TYPES, CHAINS)))));
	}

	public void testInlayPreviewResourcesShowTargetNotAlias() throws Exception {
		Pattern marker = Pattern.compile("/\\*<#(.*?)#>\\*/", Pattern.DOTALL);
		for (AliasInlayDuplicationNotifier.Surface surface : AliasInlayDuplicationNotifier.SURFACES) {
			String path = "inlayProviders/" + surface.aliasProviderId() + "/preview.java";
			InputStream in = getClass().getClassLoader().getResourceAsStream(path);
			assertNotNull("missing preview resource: " + path, in);
			String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			Matcher m = marker.matcher(text);
			int hints = 0;
			while (m.find()) {
				hints++;
				String hint = m.group(1);
				assertTrue(path + " hint must read the target: " + hint, hint.contains("Date"));
				assertFalse(path + " hint must not leak the alias: " + hint, hint.contains("JDate"));
			}
			assertTrue(path + " must embed at least one inlay marker", hints > 0);
		}
	}
}

package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInsight.intention.IntentionAction;
import com.intellij.codeInspection.LocalInspectionEP;
import com.intellij.codeInspection.LocalInspectionTool;

import java.util.List;

public abstract class ImportAliasInspectionTestBase extends AliasIdeTestBase {

	protected List<HighlightInfo> highlight(String source, LocalInspectionTool... enable) {
		myFixture.configureByText("H.java", source);
		if (enable.length > 0) {
			myFixture.enableInspections(enable);
		}
		return myFixture.doHighlighting();
	}

	protected static boolean hasAnywhere(List<HighlightInfo> infos, String needle) {
		return infos.stream().anyMatch(info -> info.getDescription() != null && info.getDescription().contains(needle));
	}

	protected static long count(List<HighlightInfo> infos, String needle) {
		return infos.stream()
				.filter(info -> info.getDescription() != null && info.getDescription().contains(needle))
				.count();
	}

	protected String underlined(HighlightInfo info) {
		return myFixture.getFile().getText().substring(info.getStartOffset(), info.getEndOffset());
	}

	protected static List<HighlightInfo> withMessage(List<HighlightInfo> infos, String message) {
		return infos.stream().filter(info -> message.equals(info.getDescription())).toList();
	}

	protected void assertProblem(List<HighlightInfo> infos, String message, String span) {
		List<HighlightInfo> matches = withMessage(infos, message);
		assertEquals("exactly one <" + message + "> among " + descriptions(infos), 1, matches.size());
		assertEquals("underlined span of <" + message + '>', span, underlined(matches.get(0)));
	}

	protected List<String> underlinedTexts(List<HighlightInfo> infos, String message) {
		return withMessage(infos, message).stream().map(this::underlined).toList();
	}

	protected static List<String> descriptions(List<HighlightInfo> infos) {
		return infos.stream().map(HighlightInfo::getDescription).filter(d -> d != null).toList();
	}

	protected String applyFix(String source, LocalInspectionTool inspection, String fixName) {
		myFixture.configureByText("H.java", source);
		myFixture.enableInspections(inspection);
		IntentionAction fix = myFixture.getAllQuickFixes().stream()
				.filter(action -> action.getText().contains(fixName))
				.findFirst()
				.orElseThrow(() -> new AssertionError("no quick-fix '" + fixName + "' offered"));
		myFixture.launchAction(fix);
		return myFixture.getFile().getText();
	}

	protected static LocalInspectionEP registration(String implementationClass) {
		for (LocalInspectionEP ep : LocalInspectionEP.LOCAL_INSPECTION.getExtensionList()) {
			if (implementationClass.equals(ep.implementationClass)) {
				return ep;
			}
		}
		return null;
	}
}

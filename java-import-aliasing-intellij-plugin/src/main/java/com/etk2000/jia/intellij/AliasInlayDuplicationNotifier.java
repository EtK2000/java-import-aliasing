package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hints.declarative.DeclarativeInlayHintsSettings;
import com.intellij.codeInsight.hints.declarative.impl.DeclarativeInlayHintsPassFactory;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationGroup;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiJavaFile;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Offers to disable a built-in type hint while its alias-aware counterpart is on too, since both render. */
final class AliasInlayDuplicationNotifier {

	private static final Logger LOG = Logger.getInstance(AliasInlayDuplicationNotifier.class);
	private static final String NOTIFICATION_GROUP = "Java Import Aliasing";

	@VisibleForTesting
	record Surface(@NotNull String aliasProviderId, @NotNull String builtinProviderId, boolean builtinEnabledByDefault,
			@NotNull String label) {}

	@VisibleForTesting
	static final List<Surface> SURFACES = List.of(
			new Surface("jia.implicit.types", "java.implicit.types", false, "Implicit types"),
			new Surface("jia.implicit.lambdaParameter", "java.implicit.lambdaParameter", true, "Lambda parameter types"),
			new Surface("jia.method.chains", "java.method.chains", true, "Method chains"));

	@Service(Service.Level.PROJECT)
	@VisibleForTesting
	static final class NotifiedState {
		private final Set<String> knownDuplicated = new HashSet<>();

		public synchronized @NotNull List<Surface> diffAndCommit(@NotNull List<Surface> currentlyDuplicated) {
			List<Surface> newly = new ArrayList<>();
			Set<String> currentIds = new HashSet<>();
			for (Surface surface : currentlyDuplicated) {
				currentIds.add(surface.aliasProviderId());
				if (!knownDuplicated.contains(surface.aliasProviderId())) {
					newly.add(surface);
				}
			}
			knownDuplicated.clear();
			knownDuplicated.addAll(currentIds);
			return newly;
		}
	}

	private AliasInlayDuplicationNotifier() {}

	static void checkAndNotify(@Nullable Project project) {
		if (project == null || project.isDisposed()) {
			return;
		}
		try {
			DeclarativeInlayHintsSettings settings = DeclarativeInlayHintsSettings.Companion.getInstance();
			List<Surface> duplicated = duplicatedSurfaces(settings::isProviderEnabled);
			List<Surface> newlyDuplicated = project.getService(NotifiedState.class).diffAndCommit(duplicated);
			if (newlyDuplicated.isEmpty()) {
				return;
			}
			NotificationGroup group = NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP);
			if (group == null) {
				LOG.warn("notification group '" + NOTIFICATION_GROUP + "' is not registered; cannot offer to disable "
						+ "the duplicated built-in inlay hint(s)");
				return;
			}
			offer(project, settings, group, newlyDuplicated);
		}
		catch (Exception e) {
			LOG.warn("failed to offer disabling duplicate inlay hints", e);
		}
	}

	@VisibleForTesting
	static @NotNull List<Surface> duplicatedSurfaces(@NotNull Function<String, Boolean> enabledState) {
		List<Surface> duplicated = new ArrayList<>();
		for (Surface surface : SURFACES) {
			boolean ours = resolve(enabledState, surface.aliasProviderId(), false);
			boolean builtin = resolve(enabledState, surface.builtinProviderId(), surface.builtinEnabledByDefault());
			if (ours && builtin) {
				duplicated.add(surface);
			}
		}
		return duplicated;
	}

	private static boolean resolve(Function<String, Boolean> enabledState, String providerId, boolean byDefault) {
		Boolean state = enabledState.apply(providerId);
		return state != null ? state : byDefault;
	}

	private static void offer(Project project, DeclarativeInlayHintsSettings settings, NotificationGroup group,
			List<Surface> duplicated) {
		boolean plural = duplicated.size() > 1;
		String labels = duplicated.stream().map(Surface::label).collect(Collectors.joining(", "));
		String content = "The alias-aware type hints are on together with the built-in " + labels + " hint"
				+ (plural ? "s" : "") + ", so each renders twice. Disable the built-in hint" + (plural ? "s" : "")
				+ " to keep only the alias-resolved version.";
		Notification notification = group.createNotification("Duplicate type hints", content, NotificationType.INFORMATION);
		notification.addAction(NotificationAction.createSimple("Disable the built-in hint" + (plural ? "s" : ""), () -> {
			disableBuiltins(settings, duplicated);
			notification.expire();
		}));
		notification.notify(project);
	}

	@VisibleForTesting
	static void disableBuiltins(DeclarativeInlayHintsSettings settings, List<Surface> duplicated) {
		for (Surface surface : duplicated) {
			settings.setProviderEnabled(surface.builtinProviderId(), false);
		}
		// The settings are application-wide, so every open project's Java editors go stale, not just this one's.
		for (Editor editor : EditorFactory.getInstance().getAllEditors()) {
			Project owner = editor.getProject();
			if (owner != null && !owner.isDisposed()
					&& PsiDocumentManager.getInstance(owner).getPsiFile(editor.getDocument()) instanceof PsiJavaFile) {
				DeclarativeInlayHintsPassFactory.Companion.scheduleRecompute(editor, owner);
			}
		}
	}
}

package com.etk2000.jia.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;

/** Stands in for the Android Gradle Plugin under its {@code com.android.base} id (see {@code META-INF/gradle-plugins}). */
public class AndroidBasePluginStub implements Plugin<Project> {
	@Override
	public void apply(Project project) {
	}
}

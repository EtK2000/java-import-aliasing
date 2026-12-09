package com.etk2000.jia.javac;

import com.sun.source.util.JavacTask;
import com.sun.source.util.Plugin;
import com.sun.source.util.Trees;
import com.sun.tools.javac.api.BasicJavacTask;
import com.sun.tools.javac.util.Context;

/**
 * Registered via {@code META-INF/services/com.sun.source.util.Plugin} and activated with
 * {@code -Xplugin:ImportAlias}.
 */
public class ImportAliasPlugin implements Plugin {

	/** Created by javac's service loader. */
	public ImportAliasPlugin() {
	}

	@Override
	public String getName() {
		return "ImportAlias";
	}

	@Override
	public void init(JavacTask task, String... args) {
		Context context = ((BasicJavacTask) task).getContext();
		task.addTaskListener(new ImportAliasTaskListener(context, Trees.instance(task)));
	}
}

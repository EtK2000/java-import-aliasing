package com.etk2000.jia.javac;

import com.sun.source.util.TaskEvent;
import com.sun.source.util.TaskListener;
import com.sun.source.util.Trees;
import com.sun.tools.javac.tree.JCTree.JCCompilationUnit;
import com.sun.tools.javac.tree.TreeMaker;
import com.sun.tools.javac.util.Context;
import com.sun.tools.javac.util.Names;

final class ImportAliasTaskListener implements TaskListener {
	private final Names names;
	private final Trees trees;
	private final TreeMaker maker;

	ImportAliasTaskListener(Context context, Trees trees) {
		this.maker = TreeMaker.instance(context);
		this.names = Names.instance(context);
		this.trees = trees;
	}

	@Override
	public void finished(TaskEvent event) {
		if (event.getKind() != TaskEvent.Kind.PARSE)
			return;

		if (event.getCompilationUnit() instanceof JCCompilationUnit compilationUnit)
			new AliasTranslator(maker, names, trees, compilationUnit).translate(compilationUnit);
	}
}

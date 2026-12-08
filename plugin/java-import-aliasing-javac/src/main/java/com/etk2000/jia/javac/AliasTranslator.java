package com.etk2000.jia.javac;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.Trees;
import com.sun.tools.javac.tree.JCTree;
import com.sun.tools.javac.tree.JCTree.JCAnnotation;
import com.sun.tools.javac.tree.JCTree.JCArrayTypeTree;
import com.sun.tools.javac.tree.JCTree.JCAssign;
import com.sun.tools.javac.tree.JCTree.JCBlock;
import com.sun.tools.javac.tree.JCTree.JCCase;
import com.sun.tools.javac.tree.JCTree.JCCatch;
import com.sun.tools.javac.tree.JCTree.JCClassDecl;
import com.sun.tools.javac.tree.JCTree.JCEnhancedForLoop;
import com.sun.tools.javac.tree.JCTree.JCExpression;
import com.sun.tools.javac.tree.JCTree.JCFieldAccess;
import com.sun.tools.javac.tree.JCTree.JCForLoop;
import com.sun.tools.javac.tree.JCTree.JCIdent;
import com.sun.tools.javac.tree.JCTree.JCInstanceOf;
import com.sun.tools.javac.tree.JCTree.JCLambda;
import com.sun.tools.javac.tree.JCTree.JCLiteral;
import com.sun.tools.javac.tree.JCTree.JCMemberReference;
import com.sun.tools.javac.tree.JCTree.JCMethodDecl;
import com.sun.tools.javac.tree.JCTree.JCMethodInvocation;
import com.sun.tools.javac.tree.JCTree.JCNewArray;
import com.sun.tools.javac.tree.JCTree.JCNewClass;
import com.sun.tools.javac.tree.JCTree.JCRecordPattern;
import com.sun.tools.javac.tree.JCTree.JCTry;
import com.sun.tools.javac.tree.JCTree.JCTypeApply;
import com.sun.tools.javac.tree.JCTree.JCTypeCast;
import com.sun.tools.javac.tree.JCTree.JCTypeIntersection;
import com.sun.tools.javac.tree.JCTree.JCTypeParameter;
import com.sun.tools.javac.tree.JCTree.JCTypeUnion;
import com.sun.tools.javac.tree.JCTree.JCVariableDecl;
import com.sun.tools.javac.tree.JCTree.JCWildcard;
import com.sun.tools.javac.tree.TreeInfo;
import com.sun.tools.javac.tree.TreeMaker;
import com.sun.tools.javac.tree.TreeTranslator;
import com.sun.tools.javac.util.List;
import com.sun.tools.javac.util.ListBuffer;
import com.sun.tools.javac.util.Name;
import com.sun.tools.javac.util.Names;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.lang.model.SourceVersion;
import javax.tools.Diagnostic.Kind;

final class AliasTranslator extends TreeTranslator {

	private static final String ANNOTATION_PACKAGE = "com.etk2000.jia";

	/** Selectors whose qualifier Java always reads as a type, so a same-named variable cannot claim it. */
	private static final Set<String> TYPE_QUALIFIED_SELECTORS = Set.of("class", "this", "super");

	/**
	 * One lexical scope. {@code types} (member, local and type-parameter names) hide an outer alias and a target's
	 * leading name; {@code variables} obscure an alias used as a qualifier, as JLS 6.4.2 prefers a variable to a type.
	 */
	private static final class Frame {
		final Map<String, Declaration> aliases = new HashMap<>();
		final Set<String> types = new HashSet<>();
		final Set<String> variables = new HashSet<>();
	}

	private record Alias(Declaration declaration, Frame owner) {
	}

	private record Declaration(JCAnnotation annotation, JCExpression type, String alias, String target) {
	}

	private final TreeMaker maker;
	private final Names names;
	private final Trees trees;
	private final CompilationUnitTree unit;
	private final Deque<Frame> frames = new ArrayDeque<>();
	/** Trees {@link #qualified} built: final already, and re-translating one would expand its leading name again. */
	private final Set<JCTree> generated = Collections.newSetFromMap(new IdentityHashMap<>());
	/** Declarations already reported as captured, so the error appears once on the {@code @Import}, not per use. */
	private final Set<Declaration> reportedCaptures = new HashSet<>();
	private final Map<String, String> singleTypeImports = new HashMap<>();
	private final Set<String> onDemandImports = new HashSet<>();

	AliasTranslator(TreeMaker maker, Names names, Trees trees, CompilationUnitTree unit) {
		this.maker = maker;
		this.names = names;
		this.trees = trees;
		this.unit = unit;
		for (ImportTree imp : unit.getImports()) {
			String qualified = imp.getQualifiedIdentifier().toString();
			if (imp.isStatic()) {
				continue;
			}
			if (qualified.endsWith(".*")) {
				onDemandImports.add(qualified.substring(0, qualified.length() - 2));
			}
			else {
				singleTypeImports.put(qualified.substring(qualified.lastIndexOf('.') + 1), qualified);
			}
		}
		frames.push(fileFrame());
	}

	private Frame fileFrame() {
		Frame frame = new Frame();
		for (ImportTree imp : unit.getImports()) {
			if (imp.isStatic() && imp.getQualifiedIdentifier() instanceof MemberSelectTree member
					&& !member.getIdentifier().contentEquals("*")) {
				frame.variables.add(member.getIdentifier().toString());
			}
		}
		return frame;
	}

	@Override
	public void visitClassDef(JCClassDecl tree) {
		// A class's own annotations sit outside its body, so they see only the enclosing aliases (JLS 6.3).
		tree.mods = translate(tree.mods);
		if (!tree.name.isEmpty()) {
			frames.peek().types.add(tree.name.toString());
		}
		Frame frame = classFrame(tree);
		collectAliases(tree, frame);
		frames.push(frame);
		try {
			tree.extending = rewriteType(tree.extending);
			tree.implementing = rewriteAll(tree.implementing);
			tree.permitting = rewriteAll(tree.permitting);
			rewriteBounds(tree.typarams);
			tree.typarams = translateTypeParams(tree.typarams);
			tree.extending = translate(tree.extending);
			tree.implementing = translate(tree.implementing);
			tree.permitting = translate(tree.permitting);
			tree.defs = translate(tree.defs);
			result = tree;
		}
		finally {
			frames.pop();
		}
	}

	private static Frame classFrame(JCClassDecl tree) {
		Frame frame = new Frame();
		for (JCTypeParameter typaram : tree.typarams) {
			frame.types.add(typaram.name.toString());
		}
		for (JCTree def : tree.defs) {
			if (def instanceof JCClassDecl member) {
				frame.types.add(member.name.toString());
			}
			else if (def instanceof JCVariableDecl field) {
				frame.variables.add(field.name.toString());
			}
		}
		return frame;
	}

	@Override
	public void visitMethodDef(JCMethodDecl tree) {
		Frame frame = new Frame();
		for (JCTypeParameter typaram : tree.typarams) {
			frame.types.add(typaram.name.toString());
		}
		frames.push(frame);
		try {
			tree.restype = rewriteType(tree.restype);
			tree.thrown = rewriteAll(tree.thrown);
			rewriteBounds(tree.typarams);
			super.visitMethodDef(tree);
		}
		finally {
			frames.pop();
		}
	}

	@Override
	public void visitVarDef(JCVariableDecl tree) {
		frames.peek().variables.add(tree.name.toString());
		tree.vartype = rewriteType(tree.vartype);
		super.visitVarDef(tree);
	}

	@Override
	public void visitBlock(JCBlock tree) {
		inNewFrame(() -> super.visitBlock(tree));
	}

	@Override
	public void visitLambda(JCLambda tree) {
		inNewFrame(() -> super.visitLambda(tree));
	}

	@Override
	public void visitForLoop(JCForLoop tree) {
		inNewFrame(() -> super.visitForLoop(tree));
	}

	@Override
	public void visitForeachLoop(JCEnhancedForLoop tree) {
		inNewFrame(() -> super.visitForeachLoop(tree));
	}

	@Override
	public void visitTry(JCTry tree) {
		inNewFrame(() -> super.visitTry(tree));
	}

	@Override
	public void visitCatch(JCCatch tree) {
		inNewFrame(() -> super.visitCatch(tree));
	}

	@Override
	public void visitCase(JCCase tree) {
		inNewFrame(() -> super.visitCase(tree));
	}

	private void inNewFrame(Runnable visit) {
		frames.push(new Frame());
		try {
			visit.run();
		}
		finally {
			frames.pop();
		}
	}

	@Override
	public void visitNewClass(JCNewClass tree) {
		tree.clazz = rewriteType(tree.clazz);
		tree.typeargs = rewriteAll(tree.typeargs);
		super.visitNewClass(tree);
	}

	@Override
	public void visitApply(JCMethodInvocation tree) {
		tree.typeargs = rewriteAll(tree.typeargs);
		super.visitApply(tree);
	}

	@Override
	public void visitReference(JCMemberReference tree) {
		if (tree.expr instanceof JCIdent ident) {
			if (!isVariable(ident.name.toString())) {
				tree.expr = rewriteIdent(ident, true);
			}
		}
		else if (!(tree.expr instanceof JCFieldAccess)) {
			tree.expr = rewriteType(tree.expr);
		}
		tree.typeargs = rewriteAll(tree.typeargs);
		super.visitReference(tree);
	}

	@Override
	public void visitTypeTest(JCInstanceOf tree) {
		if (tree.pattern instanceof JCExpression type) {
			tree.pattern = rewriteType(type);
		}
		super.visitTypeTest(tree);
	}

	@Override
	public void visitRecordPattern(JCRecordPattern tree) {
		tree.deconstructor = rewriteType(tree.deconstructor);
		super.visitRecordPattern(tree);
	}

	@Override
	public void visitNewArray(JCNewArray tree) {
		tree.elemtype = rewriteType(tree.elemtype);
		super.visitNewArray(tree);
	}

	@Override
	public void visitTypeCast(JCTypeCast tree) {
		tree.clazz = rewriteType((JCExpression) tree.clazz);
		super.visitTypeCast(tree);
	}

	@Override
	public void visitSelect(JCFieldAccess tree) {
		rewriteQualifier(tree, TYPE_QUALIFIED_SELECTORS.contains(tree.name.toString()));
		super.visitSelect(tree);
	}

	@Override
	public void visitAnnotation(JCAnnotation tree) {
		if (tree.annotationType instanceof JCExpression type) {
			tree.annotationType = rewriteType(type);
		}
		super.visitAnnotation(tree);
	}

	private void rewriteQualifier(JCFieldAccess tree, boolean typeContext) {
		if (generated.contains(tree)) {
			return;
		}
		if (tree.selected instanceof JCIdent ident) {
			if (!generated.contains(ident) && (typeContext || !isVariable(ident.name.toString()))) {
				tree.selected = rewriteIdent(ident, !typeContext);
			}
		}
		else if (tree.selected instanceof JCFieldAccess inner) {
			rewriteQualifier(inner, typeContext);
		}
		else if (tree.selected instanceof JCArrayTypeTree array) {
			tree.selected = rewriteType(array);
		}
	}

	private JCExpression rewriteType(JCExpression type) {
		if (type instanceof JCIdent ident) {
			return rewriteIdent(ident, false);
		}
		if (type instanceof JCFieldAccess access) {
			rewriteQualifier(access, true);
			return access;
		}
		if (type instanceof JCTypeApply generic) {
			generic.clazz = rewriteType(generic.clazz);
			generic.arguments = rewriteAll(generic.arguments);
			return generic;
		}
		if (type instanceof JCArrayTypeTree array) {
			array.elemtype = rewriteType(array.elemtype);
			return array;
		}
		if (type instanceof JCWildcard wildcard) {
			if (wildcard.inner instanceof JCExpression bound) {
				wildcard.inner = rewriteType(bound);
			}
			return wildcard;
		}
		if (type instanceof JCTypeUnion union) {
			union.alternatives = rewriteAll(union.alternatives);
			return union;
		}
		if (type instanceof JCTypeIntersection intersection) {
			intersection.bounds = rewriteAll(intersection.bounds);
			return intersection;
		}
		return type;
	}

	/** @param qualifier whether {@code ident} is an ambiguous qualifier, where a variable named like the target wins */
	private JCExpression rewriteIdent(JCIdent ident, boolean qualifier) {
		Alias alias = lookup(ident.name.toString());
		if (alias == null) {
			return ident;
		}
		Declaration declaration = alias.declaration();
		String leading = leadingName(declaration.target());
		if (isHiddenHere(leading, alias.owner(), qualifier) && reportedCaptures.add(declaration)) {
			error(declaration.type(), "@Import target '" + declaration.target() + "': '" + leading
					+ "' is hidden by a nearer declaration where alias '" + ident.name
					+ "' is used; write the target fully qualified");
		}
		return qualified(declaration.target(), ident.pos);
	}

	private Alias lookup(String name) {
		for (Frame frame : frames) {
			if (frame.types.contains(name)) {
				return null;
			}
			Declaration declaration = frame.aliases.get(name);
			if (declaration != null) {
				return new Alias(declaration, frame);
			}
		}
		return null;
	}

	/**
	 * Whether {@code leading} means something here other than at the {@code @Import}, which sits outside the body of
	 * the class that declares it: a type declared between there and here would capture the expanded target.
	 */
	private boolean isHiddenHere(String leading, Frame owner, boolean qualifier) {
		if (qualifier && isVariable(leading)) {
			return true;
		}
		for (Frame frame : frames) {
			if (frame.types.contains(leading)) {
				return true;
			}
			if (frame == owner) {
				return false;
			}
		}
		return false;
	}

	private boolean isVariable(String name) {
		for (Frame frame : frames) {
			if (frame.variables.contains(name)) {
				return true;
			}
		}
		return false;
	}

	private void rewriteBounds(List<JCTypeParameter> typarams) {
		for (JCTypeParameter typaram : typarams) {
			typaram.bounds = rewriteAll(typaram.bounds);
		}
	}

	private List<JCExpression> rewriteAll(List<JCExpression> types) {
		if (types == null) {
			return null;
		}
		ListBuffer<JCExpression> out = new ListBuffer<>();
		for (JCExpression type : types) {
			out.add(rewriteType(type));
		}
		return out.toList();
	}

	private JCExpression qualified(String fqcn, int pos) {
		maker.at(pos);
		String[] parts = fqcn.split("\\.");
		JCExpression expr = maker.Ident(names.fromString(parts[0]));
		generated.add(expr);
		for (int i = 1; i < parts.length; i++) {
			expr = maker.Select(expr, names.fromString(parts[i]));
			generated.add(expr);
		}
		return expr;
	}

	private void collectAliases(JCClassDecl clazz, Frame frame) {
		Map<String, Declaration> declarations = new LinkedHashMap<>();
		for (JCAnnotation annotation : clazz.mods.annotations) {
			if (isOurs(annotation.annotationType, "Import")) {
				declare(declarations, annotation);
			}
			else if (isOurs(annotation.annotationType, "Imports")) {
				for (JCExpression nested : importsValue(annotation)) {
					if (nested instanceof JCAnnotation inner && isOurs(inner.annotationType, "Import")) {
						declare(declarations, inner);
					}
				}
			}
		}
		for (Declaration declaration : declarations.values()) {
			if (isUsable(declaration, declarations.keySet(), frame, clazz)) {
				frame.aliases.put(declaration.alias(), declaration);
			}
		}
	}

	/**
	 * Whether {@code type} names {@code com.etk2000.jia.<simpleName>}, decided by Java's own precedence for a simple
	 * name (JLS 6.4.1): a type declared in this file, then a single-type import, then the current package, then an
	 * on-demand import. Only this file is visible at parse time, so a same-named type elsewhere in the current package
	 * cannot be seen and loses to an on-demand import of ours.
	 */
	private boolean isOurs(JCTree type, String simpleName) {
		String ours = ANNOTATION_PACKAGE + "." + simpleName;
		if (type instanceof JCFieldAccess access) {
			return ours.equals(flatten(access));
		}
		if (!(type instanceof JCIdent ident) || !ident.name.contentEquals(simpleName)) {
			return false;
		}
		String imported = singleTypeImports.get(simpleName);
		if (imported != null) {
			return imported.equals(ours);
		}
		if (declaresTopLevelType(simpleName)) {
			return false;
		}
		ExpressionTree packageName = unit.getPackageName();
		return packageName != null && ANNOTATION_PACKAGE.equals(packageName.toString())
				|| onDemandImports.contains(ANNOTATION_PACKAGE);
	}

	private boolean declaresTopLevelType(String simpleName) {
		for (Tree declaration : unit.getTypeDecls()) {
			if (declaration instanceof JCClassDecl clazz && clazz.name.contentEquals(simpleName)) {
				return true;
			}
		}
		return false;
	}

	private void declare(Map<String, Declaration> declarations, JCAnnotation annotation) {
		JCExpression typeArg = null;
		JCExpression asArg = null;
		for (JCExpression arg : annotation.args) {
			if (arg instanceof JCAssign assign && assign.lhs instanceof JCIdent lhs) {
				if (lhs.name.contentEquals("type")) {
					typeArg = assign.rhs;
				}
				else if (lhs.name.contentEquals("as")) {
					asArg = assign.rhs;
				}
			}
		}

		if (!(typeArg instanceof JCFieldAccess literal) || !literal.name.contentEquals("class")) {
			error(annotation, "@Import is missing 'type = SomeType.class'");
			return;
		}
		String target = flatten(literal.selected);
		if (target == null) {
			error(typeArg, "@Import 'type' must be a class, interface, enum, record or annotation, not '"
					+ literal.selected + "'");
			return;
		}
		if (asArg == null) {
			error(annotation, "@Import is missing 'as'");
			return;
		}
		String alias = stringValue(asArg);
		if (alias == null) {
			error(asArg, "@Import 'as' must be a string literal; constants aren't supported, because aliases are "
					+ "applied before constants are evaluated");
			return;
		}
		if (!isValidIdentifier(alias)) {
			error(asArg, "@Import 'as' must be a valid Java identifier, not '" + alias + "'");
			return;
		}
		if (declarations.containsKey(alias)) {
			error(annotation, "Duplicate alias '" + alias + "': more than one @Import on this class declares it");
			return;
		}
		declarations.put(alias, new Declaration(annotation, typeArg, alias, target));
	}

	private boolean isUsable(Declaration declaration, Set<String> declared, Frame frame, JCClassDecl clazz) {
		String alias = declaration.alias();
		String target = declaration.target();
		String leading = leadingName(target);
		// Inside the class the leading name would read as that alias, unlike at the annotation. A lone `Date` aliased
		// as "Date" is the exception: just a redundant re-binding.
		if (declared.contains(leading) && (!leading.equals(alias) || !leading.equals(target))) {
			error(declaration.type(), "@Import target '" + target + "': '" + leading
					+ "' is an alias declared on this class; write the target fully qualified (type = "
					+ throughImports(target, "<package>." + target) + ".class)");
			return false;
		}
		if (frame.types.contains(alias)) {
			error(declaration.annotation(), "Alias '" + alias + "' clashes with the type '" + alias
					+ "' declared in '" + clazz.name + "'");
			return false;
		}
		String importedType = singleTypeImports.get(alias);
		if (importedType != null && !importedType.equals(throughImports(target, target))) {
			error(declaration.annotation(), "Alias '" + alias + "' clashes with the single-type import of '"
					+ importedType + "'");
			return false;
		}
		return true;
	}

	/** {@code target} with its leading name expanded through a single-type import, or {@code fallback} when none binds it. */
	private String throughImports(String target, String fallback) {
		String leading = leadingName(target);
		String imported = singleTypeImports.get(leading);
		return imported == null ? fallback : imported + target.substring(leading.length());
	}

	private static String leadingName(String target) {
		int dot = target.indexOf('.');
		return dot < 0 ? target : target.substring(0, dot);
	}

	private List<JCExpression> importsValue(JCAnnotation annotation) {
		for (JCExpression arg : annotation.args) {
			JCExpression value = arg instanceof JCAssign assign ? assign.rhs : arg;
			if (value instanceof JCNewArray array)
				return array.elems;

			if (value instanceof JCAnnotation lone)
				return List.of(lone);
		}
		return List.nil();
	}


	private static String flatten(JCTree expr) {
		Name name = TreeInfo.fullName(expr);
		return name == null ? null : name.toString();
	}

	private String stringValue(JCExpression expr) {
		return expr instanceof JCLiteral literal && literal.value instanceof String value ? value : null;
	}

	private boolean isValidIdentifier(String value) {
		return SourceVersion.isIdentifier(value) && !SourceVersion.isKeyword(value);
	}

	private void error(JCTree tree, String message) {
		trees.printMessage(Kind.ERROR, message, tree, unit);
	}
}
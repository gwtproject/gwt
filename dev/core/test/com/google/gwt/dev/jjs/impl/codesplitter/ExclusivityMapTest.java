/*
 * Copyright 2026 GWT Project Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.google.gwt.dev.jjs.impl.codesplitter;

import com.google.gwt.dev.CompilerContext;
import com.google.gwt.dev.PrecompileTaskOptions;
import com.google.gwt.dev.PrecompileTaskOptionsImpl;
import com.google.gwt.dev.jjs.ast.JDeclaredType;
import com.google.gwt.dev.jjs.ast.JField;
import com.google.gwt.dev.jjs.ast.JMethod;
import com.google.gwt.dev.jjs.ast.JNode;
import com.google.gwt.dev.jjs.ast.JReferenceType;
import com.google.gwt.dev.jjs.ast.JRunAsync;
import com.google.gwt.dev.jjs.ast.RuntimeConstants;
import com.google.gwt.dev.jjs.impl.ControlFlowAnalyzer;
import com.google.gwt.dev.jjs.impl.FullCompileTestBase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tests that {@link ExclusivityMap#computeExclusivityMapByBisection} is equivalent to
 * {@link ExclusivityMap#computeExclusivityMap}.
 */
public class ExclusivityMapTest extends FullCompileTestBase {

  private static final int RUN_ASYNC_COUNT = 9;

  private ControlFlowAnalyzer completeCfa;
  private ControlFlowAnalyzer initialCfa;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    compileSnippetToJS(createProgram());
    assertEquals(RUN_ASYNC_COUNT, jProgram.getRunAsyncs().size());
    initialCfa = CodeSplitter.computeInitiallyLive(jProgram);
    completeCfa = new ControlFlowAnalyzer(jProgram);
    completeCfa.traverseEverything();
  }

  public void testNoFragments() {
    assertSameMap(createFragments(0, 1));
  }

  public void testOneRunAsyncPerFragment() {
    for (int count = 1; count <= RUN_ASYNC_COUNT; count++) {
      assertSameMap(createFragments(count, 1));
    }
  }

  public void testManyRunAsyncsPerFragment() {
    for (int runAsyncsPerFragment = 2; runAsyncsPerFragment <= 4; runAsyncsPerFragment++) {
      assertSameMap(createFragments(RUN_ASYNC_COUNT, runAsyncsPerFragment));
    }
  }

  public void testAssignment() {
    List<Fragment> fragments = createFragments(RUN_ASYNC_COUNT, 1);
    ExclusivityMap map = ExclusivityMap.computeExclusivityMapByBisection(fragments, completeCfa,
        initialCfa);

    // Only used in the split point 4.
    assertExclusiveTo(map, fragments, 4, "test.EntryPoint$Only4.only4()V");
    // Used in the split points 3, 4 and 5.
    assertExclusiveTo(map, fragments, -1, "test.EntryPoint$Group1.group1()V");
    // Live only when both 3 and 4 are loaded: the method is called in 3 and the type is
    // instantiated in 4. It is assigned to the first one.
    assertExclusiveTo(map, fragments, 3, "test.EntryPoint$Pair4.pair4()V");
    // Same for the first and the last split points.
    assertExclusiveTo(map, fragments, 0, "test.EntryPoint$Pair0.pair0()V");
  }

  public void testRollback() {
    ControlFlowAnalyzer cfa = ControlFlowAnalyzer.createCopyWithRollback(initialCfa);
    List<JRunAsync> runAsyncs = jProgram.getRunAsyncs();
    int initialMark = cfa.mark();
    cfa.traverseFromRunAsync(runAsyncs.get(0));
    Set<JNode> liveFieldsAndMethods = new HashSet<>(cfa.getLiveFieldsAndMethods());
    Set<JField> fieldsWritten = new HashSet<>(cfa.getFieldsWritten());
    Set<JReferenceType> instantiatedTypes = new HashSet<>(cfa.getInstantiatedTypes());

    int mark = cfa.mark();
    cfa.traverseFromRunAsync(runAsyncs.get(1));
    assertFalse(liveFieldsAndMethods.equals(cfa.getLiveFieldsAndMethods()));

    cfa.rollback(mark);
    assertEquals(liveFieldsAndMethods, cfa.getLiveFieldsAndMethods());
    assertEquals(fieldsWritten, cfa.getFieldsWritten());
    assertEquals(instantiatedTypes, cfa.getInstantiatedTypes());

    cfa.rollback(initialMark);
    assertEquals(initialCfa.getLiveFieldsAndMethods(), cfa.getLiveFieldsAndMethods());
    assertEquals(initialCfa.getFieldsWritten(), cfa.getFieldsWritten());
    assertEquals(initialCfa.getInstantiatedTypes(), cfa.getInstantiatedTypes());
  }

  public void testRollbackWhenGetClassBecomesLive() {
    // Start from an empty analyzer because getClass() is initially live in the program.
    ControlFlowAnalyzer emptyCfa = new ControlFlowAnalyzer(jProgram);
    JMethod getClassMethod = jProgram.getIndexedMethod(RuntimeConstants.OBJECT_GET_CLASS);
    JMethod callsGetClass = findMethod(jProgram, "callsGetClass");
    JMethod instantiatesType = findMethod(jProgram, "instantiatesType");

    ControlFlowAnalyzer cfa = ControlFlowAnalyzer.createCopyWithRollback(emptyCfa);
    int mark = cfa.mark();
    cfa.traverseFrom(callsGetClass);
    assertTrue(cfa.getLiveFieldsAndMethods().contains(getClassMethod));
    cfa.rollback(mark);
    assertTrue(cfa.getLiveFieldsAndMethods().isEmpty());

    cfa.traverseFrom(instantiatesType);
    ControlFlowAnalyzer expected = new ControlFlowAnalyzer(emptyCfa);
    expected.traverseFrom(instantiatesType);
    assertFalse(expected.getInstantiatedTypes().isEmpty());
    assertEquals(expected.getLiveFieldsAndMethods(), cfa.getLiveFieldsAndMethods());
    assertEquals(expected.getInstantiatedTypes(), cfa.getInstantiatedTypes());
  }

  /**
   * Asserts that the method is live only in the given fragment, or in all if it is -1.
   */
  private void assertExclusiveTo(ExclusivityMap map, List<Fragment> fragments, int expected,
      String methodName) {
    JMethod method = null;
    for (JNode node : completeCfa.getLiveFieldsAndMethods()) {
      if (node instanceof JMethod && ((JMethod) node).getQualifiedName().equals(methodName)) {
        method = (JMethod) node;
      }
    }
    assertNotNull(methodName + " is not live", method);
    for (int i = 0; i < fragments.size(); i++) {
      assertEquals(methodName + " in " + i, expected == -1 || expected == i,
          map.isLiveInFragment(fragments.get(i), method));
    }
  }

  private void assertSameMap(List<Fragment> fragments) {
    Map<Fragment, ControlFlowAnalyzer> notExclusiveCfaByFragment = new HashMap<>();
    for (Fragment fragment : fragments) {
      ControlFlowAnalyzer cfa = new ControlFlowAnalyzer(initialCfa);
      for (Fragment otherFragment : fragments) {
        if (otherFragment != fragment) {
          for (JRunAsync runAsync : otherFragment.getRunAsyncs()) {
            cfa.traverseFromRunAsync(runAsync);
          }
        }
      }
      notExclusiveCfaByFragment.put(fragment, cfa);
    }
    ExclusivityMap expected = ExclusivityMap.computeExclusivityMap(fragments, completeCfa,
        notExclusiveCfaByFragment);
    ExclusivityMap actual = ExclusivityMap.computeExclusivityMapByBisection(fragments,
        completeCfa, initialCfa);

    // An atom that is not exclusive is live in every fragment, including this one.
    List<Fragment> allFragments = new ArrayList<>(fragments);
    allFragments.add(createFragment(fragments.size() + 1));

    Set<JNode> fieldsAndMethods = new HashSet<>(completeCfa.getLiveFieldsAndMethods());
    fieldsAndMethods.addAll(completeCfa.getFieldsWritten());
    for (Fragment fragment : allFragments) {
      for (JNode node : fieldsAndMethods) {
        if (node instanceof JField) {
          JField field = (JField) node;
          assertEquals(field.getQualifiedName(), expected.isLiveInFragment(fragment, field),
              actual.isLiveInFragment(fragment, field));
        } else if (node instanceof JMethod) {
          JMethod method = (JMethod) node;
          assertEquals(method.getQualifiedName(), expected.isLiveInFragment(fragment, method),
              actual.isLiveInFragment(fragment, method));
        }
      }
      for (JReferenceType type : completeCfa.getInstantiatedTypes()) {
        if (type instanceof JDeclaredType) {
          assertEquals(type.getName(),
              expected.isLiveInFragment(fragment, (JDeclaredType) type),
              actual.isLiveInFragment(fragment, (JDeclaredType) type));
        }
      }
    }
  }

  private static Fragment createFragment(int fragmentId) {
    Fragment fragment = new Fragment(Fragment.Type.EXCLUSIVE);
    fragment.setFragmentId(fragmentId);
    return fragment;
  }

  /**
   * Creates fragments with the first {@code runAsyncCount} split points.
   */
  private List<Fragment> createFragments(int runAsyncCount, int runAsyncsPerFragment) {
    List<Fragment> fragments = new ArrayList<>();
    for (int i = 0; i < runAsyncCount; i++) {
      if (i % runAsyncsPerFragment == 0) {
        fragments.add(createFragment(fragments.size() + 1));
      }
      fragments.get(fragments.size() - 1).addRunAsync(jProgram.getRunAsyncs().get(i));
    }
    return fragments;
  }

  private static String createProgram() {
    StringBuilder code = new StringBuilder();
    code.append("package test;\n");
    code.append("import com.google.gwt.core.client.GWT;\n");
    code.append("import com.google.gwt.core.client.RunAsyncCallback;\n");
    code.append("public class EntryPoint {\n");
    for (int i = 0; i < RUN_ASYNC_COUNT; i++) {
      int next = (i + 1) % RUN_ASYNC_COUNT;
      int group = i / 3;
      if (i % 3 == 0) {
        code.append("static class Group" + group + " {\n");
        code.append("  static Object groupField" + group + ";\n");
        code.append("  static void group" + group + "() {}\n");
        code.append("}\n");
      }
      code.append("static class Only" + i + " {\n");
      code.append("  static Object onlyField" + i + ";\n");
      code.append("  static void only" + i + "() {}\n");
      code.append("}\n");
      // Instantiated in this split point, but the method is called in the previous one.
      code.append("static class Pair" + i + " {\n");
      code.append("  static Pair" + i + " instance;\n");
      code.append("  void pair" + i + "() {}\n");
      code.append("}\n");
      code.append("static class Callback" + i + " implements RunAsyncCallback {\n");
      code.append("  public void onFailure(Throwable reason) {}\n");
      code.append("  public void onSuccess() {\n");
      code.append("    Only" + i + ".only" + i + "();\n");
      code.append("    Only" + i + ".onlyField" + i + " = new Only" + i + "();\n");
      code.append("    Group" + group + ".group" + group + "();\n");
      code.append("    Group" + group + ".groupField" + group + " = Only" + i + ".class;\n");
      code.append("    Pair" + i + ".instance = new Pair" + i + "();\n");
      code.append("    Pair" + next + ".instance.pair" + next + "();\n");
      code.append("  }\n");
      code.append("}\n");
    }
    code.append("static Object callsGetClass() { return new Object().getClass(); }\n");
    code.append("static Object instantiatesType() { return new Only0(); }\n");
    code.append("public static void onModuleLoad() {\n");
    code.append("  callsGetClass();\n");
    code.append("  instantiatesType();\n");
    for (int i = 0; i < RUN_ASYNC_COUNT; i++) {
      code.append("  GWT.runAsync(new Callback" + i + "());\n");
    }
    code.append("}\n");
    code.append("}\n");
    return code.toString();
  }

  @Override
  protected void optimizeJava() {
  }

  @Override
  protected CompilerContext provideCompilerContext() {
    PrecompileTaskOptions options = new PrecompileTaskOptionsImpl();
    options.setRunAsyncEnabled(true);
    return new CompilerContext.Builder().options(options).build();
  }
}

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
package com.google.gwt.core.linker;

import com.google.gwt.dev.jjs.SourceOrigin;
import com.google.gwt.dev.js.JsParser;
import com.google.gwt.dev.js.JsSymbolResolver;
import com.google.gwt.dev.js.ast.JsProgram;

import junit.framework.TestCase;

import java.io.StringReader;
import java.util.List;

/** Tests the module boundaries produced for a split compilation. */
public class EsModuleBindingsTest extends TestCase {
  public void testPrimaryAndLeftovers() throws Exception {
    List<String> declarations = link("var value = 1; function update() { value++; }",
        "update(); use(value);", "function use(x) { return x; }");
    assertEquals("\nexport {update,value};\n", declarations.get(0));
    String primary = "\nimport {update,value} from '../../HASH.cache.js';\n";
    String leftovers = "\nimport {use} from './2.cache.js';\n";
    assertEquals(primary + leftovers, declarations.get(1));
    assertEquals("\nexport {use};\n", declarations.get(2));
  }

  public void testShadowedNamesAndPropertyKeysStayLocal() throws Exception {
    List<String> declarations = link("var field, local, parameter;",
        "function test(parameter) { var local = {field: 2}; local.field = parameter; }");
    assertEquals("", declarations.get(0));
    assertEquals("", declarations.get(1));
  }

  public void testObjectMutationUsesLiveBinding() throws Exception {
    List<String> declarations = link("var state = {};", "state.value = 1;");
    assertEquals("\nexport {state};\n", declarations.get(0));
    assertEquals("\nimport {state} from '../../HASH.cache.js';\n", declarations.get(1));
  }

  public void testDisallowWritesAcrossModules() throws Exception {
    reject("writes imported value", "var value;", "value = 1;");
    reject("writes imported value", "var value;", "value++;");
  }

  public void testRejectAmbiguousDeclarations() throws Exception {
    reject("Ambiguous declaration", "var value;", "var value;");
  }

  public void testDoNotEagerlyImportDeferredCode() throws Exception {
    reject("Unsupported dependency", "start();", "function start() {}");
    reject("Unsupported dependency", "", "function start() {}", "start();", "");
  }

  private static List<String> link(String... fragments) throws Exception {
    JsProgram program = new JsProgram();
    program.setFragmentCount(fragments.length);
    for (int i = 0; i < fragments.length; i++) {
      JsParser.parseInto(SourceOrigin.UNKNOWN, program.getScope(), program.getFragmentBlock(i),
          new StringReader(fragments[i]));
    }
    JsSymbolResolver.exec(program);
    return EsModuleBindings.declarations(program, "HASH");
  }

  private static void reject(String reason, String... fragments) throws Exception {
    try {
      link(fragments);
      fail("Expected " + reason);
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage(), expected.getMessage().contains(reason));
    }
  }
}

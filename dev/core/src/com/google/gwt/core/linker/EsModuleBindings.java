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

import com.google.gwt.core.ext.linker.Artifact;
import com.google.gwt.dev.js.ast.JsContext;
import com.google.gwt.dev.js.ast.JsExprStmt;
import com.google.gwt.dev.js.ast.JsFunction;
import com.google.gwt.dev.js.ast.JsNameRef;
import com.google.gwt.dev.js.ast.JsProgram;
import com.google.gwt.dev.js.ast.JsStatement;
import com.google.gwt.dev.js.ast.JsVars;
import com.google.gwt.dev.js.ast.JsVisitor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Connects the global declarations of a split permutation using ES module live bindings.
 * Never turn a write into an assignment to an immutable import or pull a deferred
 * fragment into the initial download.
 */
final class EsModuleBindings {
  private final Set<String> reads = new TreeSet<>();
  private final Set<String> writes = new TreeSet<>();
  private final Set<String> exports = new TreeSet<>();
  private final Map<Integer, Set<String>> imports = new TreeMap<>();

  static final class Declarations extends Artifact<Declarations> {
    final String strongName;
    final List<String> statements;

    Declarations(String strongName, List<String> statements) {
      super(EsModuleLinker.class);
      this.strongName = strongName;
      this.statements = statements;
    }

    @Override
    public int hashCode() {
      return strongName.hashCode();
    }

    @Override
    protected int compareToComparableArtifact(Declarations other) {
      return strongName.compareTo(other.strongName);
    }

    @Override
    protected Class<Declarations> getComparableArtifactType() {
      return Declarations.class;
    }
  }

  static List<String> declarations(JsProgram program, String strongName) {
    Map<String, Integer> owners = new TreeMap<>();
    List<EsModuleBindings> modules = new ArrayList<>();
    // The linker supplies these bindings in its module prefix after code generation.
    for (String name : Arrays.asList("$wnd", "$doc", "$gwt", "$moduleName", "$moduleBase",
        "$strongName", "$gwt_version", "__gwtModuleFunction", "$sendStats", "$stats", "$sessionId",
        "__gwt_getMetaProperty", "__gwt_isKnownPropertyValue", "__gwtStartLoadingFragment")) {
      owners.put(name, 0);
    }
    for (int i = 0; i < program.getFragmentCount(); i++) {
      EsModuleBindings module = new EsModuleBindings();
      modules.add(module);
      module.analyze(program, i, owners);
    }

    for (int i = 0; i < modules.size(); i++) {
      EsModuleBindings module = modules.get(i);
      for (String name : module.reads) {
        Integer owner = owners.get(name);
        if (owner == null || owner == i) {
          continue;
        }
        if (module.writes.contains(name)) {
          throw new IllegalArgumentException("Fragment " + i + " writes imported " + name);
        }
        // The last fragment holds shared leftovers. Independent exclusive fragments
        // must never cause one another to load and invoke their onLoad callbacks.
        if (i == 0 || (owner != 0 && owner != modules.size() - 1)) {
          throw new IllegalArgumentException(
              "Unsupported dependency from fragment " + i + " to " + owner + " on " + name);
        }
        module.imports.computeIfAbsent(owner, key -> new TreeSet<>()).add(name);
        modules.get(owner).exports.add(name);
      }
    }
    List<String> result = new ArrayList<>();
    for (EsModuleBindings module : modules) {
      result.add(module.render(strongName));
    }
    return result;
  }

  private void analyze(JsProgram program, int index, Map<String, Integer> owners) {
    List<JsStatement> body = program.getFragmentBlock(index).getStatements();
    // A named function expression does not create a module-level binding.
    for (JsStatement statement : body) {
      if (statement instanceof JsVars) {
        for (JsVars.JsVar var : (JsVars) statement) {
          declare(owners, var.getName().getShortIdent(), index);
        }
      } else if (statement instanceof JsExprStmt
          && ((JsExprStmt) statement).getExpression() instanceof JsFunction) {
        JsFunction function = (JsFunction) ((JsExprStmt) statement).getExpression();
        if (function.getName() != null) {
          declare(owners, function.getName().getShortIdent(), index);
        }
      }
    }
    new JsVisitor() {
      @Override
      public void endVisit(JsNameRef ref, JsContext context) {
        if (ref.getQualifier() != null || (ref.getName() != null
            && ref.getName().getEnclosing() != program.getScope())) {
          return;
        }
        reads.add(ref.getShortIdent());
        if (context.isLvalue()) {
          writes.add(ref.getShortIdent());
        }
      }
    }.accept(program.getFragmentBlock(index));
  }

  private static void declare(Map<String, Integer> owners, String name, int index) {
    Integer existing = owners.putIfAbsent(name, index);
    if (existing != null && existing != index) {
      throw new IllegalArgumentException("Ambiguous declaration across fragments: " + name);
    }
  }

  private String render(String strongName) {
    StringBuilder result = new StringBuilder();
    for (Map.Entry<Integer, Set<String>> entry : imports.entrySet()) {
      int owner = entry.getKey();
      String path = owner == 0 ? "../../" + strongName : "./" + owner;
      result.append("\nimport {").append(String.join(",", entry.getValue()))
          .append("} from '").append(path).append(".cache.js';\n");
    }
    if (!exports.isEmpty()) {
      result.append("\nexport {").append(String.join(",", exports)).append("};\n");
    }
    return result.toString();
  }
}

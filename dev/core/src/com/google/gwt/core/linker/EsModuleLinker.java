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

import com.google.gwt.core.ext.LinkerContext;
import com.google.gwt.core.ext.TreeLogger;
import com.google.gwt.core.ext.UnableToCompleteException;
import com.google.gwt.core.ext.linker.Artifact;
import com.google.gwt.core.ext.linker.ArtifactSet;
import com.google.gwt.core.ext.linker.CompilationResult;
import com.google.gwt.core.ext.linker.LinkerOrder;
import com.google.gwt.core.ext.linker.LinkerOrder.Order;
import com.google.gwt.core.ext.linker.Shardable;
import com.google.gwt.dev.About;
import com.google.gwt.dev.js.ast.JsProgram;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Production linker for applications loaded with a module script or a JavaScript import.
 * Enable with {@code <add-linker name="esm"/>} after inheriting Core. The bootstrap,
 * permutations and deferred fragments must be served with a JavaScript MIME type.
 * Cross-origin deployments also require CORS. All application code must be strict-mode
 * compatible. Super Dev Mode and writes to bindings owned by another fragment are unsupported.
 */
@LinkerOrder(Order.PRIMARY)
@Shardable
public final class EsModuleLinker extends CrossSiteIframeLinker {
  /** Collect references before the compiler discards the resolved JavaScript AST. */
  public static void recordBindings(TreeLogger logger, JsProgram program, String strongName,
      ArtifactSet artifacts) throws UnableToCompleteException {
    try {
      artifacts.add(new EsModuleBindings.Declarations(strongName,
          EsModuleBindings.declarations(program, strongName)));
    } catch (IllegalArgumentException e) {
      logger.log(TreeLogger.ERROR, "Unable to link ES modules: " + e.getMessage());
      throw new UnableToCompleteException();
    }
  }

  @Override
  public String getDescription() {
    return "ES modules";
  }

  @Override
  protected String getSelectionScriptTemplate(TreeLogger logger, LinkerContext context) {
    return "com/google/gwt/core/linker/EsModuleTemplate.js";
  }

  @Override
  protected String getHostedFilename() {
    return "";
  }

  @Override
  protected boolean shouldInstallCode(LinkerContext context) {
    return false;
  }

  @Override
  protected String generateSelectionScript(TreeLogger logger, LinkerContext context,
      ArtifactSet artifacts, CompilationResult result) throws UnableToCompleteException {
    if (getBooleanConfigurationProperty(context, "gwt.enableMetaErrorHandlers", false)) {
      logger.log(TreeLogger.ERROR, "The esm linker does not support string-valued error handlers");
      throw new UnableToCompleteException();
    }
    // Keep module syntax outside the selection script's ES5 optimizer.
    String script = super.generateSelectionScript(logger, context, artifacts, result);
    String module = context.getModuleFunctionName();
    return script + "\n" + module + ".__startLoadingFragment = function(hash, id, failed) {\n"
        + "  import('./" + FRAGMENT_SUBDIR + "/' + hash + '/' + id + '" + FRAGMENT_EXTENSION
        + "').catch(failed);\n"
        + "};\nimport(" + module + "(new URL('.', import.meta.url).href));\n";
  }

  @Override
  protected String getModulePrefix(TreeLogger logger, LinkerContext context, String strongName) {
    return "var $wnd = window, $doc = document, $gwt = {}, $moduleName, $moduleBase;\n"
        + "var $strongName = '" + strongName + "', $gwt_version = '"
        + About.getGwtVersionNum() + "';\n"
        + "var __gwtModuleFunction = $wnd." + context.getModuleFunctionName() + ";\n"
        + "var $sendStats = __gwtModuleFunction.__sendStats;\n"
        + "$sendStats('moduleStartup', 'moduleEvalStart');\n"
        + "var $stats = $wnd.__gwtStatsEvent ? function(e) {"
        + "return $wnd.__gwtStatsEvent && $wnd.__gwtStatsEvent(e);} : null;\n"
        + "var $sessionId = $wnd.__gwtStatsSessionId || null;\n"
        + "var __gwt_getMetaProperty = __gwtModuleFunction.__gwt_getMetaProperty;\n"
        + "var __gwt_isKnownPropertyValue = __gwtModuleFunction.__gwt_isKnownPropertyValue;\n"
        + "function __gwtStartLoadingFragment(id, failed) {\n"
        + "  __gwtModuleFunction.__startLoadingFragment($strongName, id, failed);\n"
        + "  return null;\n"
        + "}\n";
  }

  @Override
  protected String wrapDeferredFragment(TreeLogger logger, LinkerContext context,
      int fragment, String js, ArtifactSet artifacts) {
    // The compiler already emits the onLoad callback at the end of the fragment.
    return js;
  }

  @Override
  protected Collection<Artifact<?>> doEmitCompilation(TreeLogger logger, LinkerContext context,
      CompilationResult result, ArtifactSet artifacts) throws UnableToCompleteException {
    if (!FRAGMENT_SUBDIR.equals(getFragmentSubdir(logger, context))) {
      logger.log(TreeLogger.ERROR, "The esm linker requires the default fragment directory");
      throw new UnableToCompleteException();
    }
    String[] js = result.getJavaScript();
    if (js.length == 1) {
      return super.doEmitCompilation(logger, context, result, artifacts);
    }

    String hash = result.getStrongName();
    String[] modules = new String[js.length];
    modules[0] = new String(generatePrimaryFragment(logger, context, result, js, artifacts),
        StandardCharsets.UTF_8);
    for (int i = 1; i < modules.length; i++) {
      modules[i] = generateDeferredFragment(logger, context, i, js[i], artifacts, result);
    }

    List<String> declarations = null;
    for (EsModuleBindings.Declarations decl : artifacts.find(EsModuleBindings.Declarations.class)) {
      if (hash.equals(decl.strongName)) {
        declarations = decl.statements;
        break;
      }
    }
    if (declarations == null) {
      logger.log(TreeLogger.ERROR, "Missing ES module bindings for " + hash);
      throw new UnableToCompleteException();
    }
    List<Artifact<?>> output = new ArrayList<>();
    for (int i = 0; i < modules.length; i++) {
      String path = i == 0 ? hash : FRAGMENT_SUBDIR + "/" + hash + "/" + i;
      // Import and export declarations are hoisted. Append them to preserve source positions.
      byte[] content = (modules[i] + declarations.get(i)).getBytes(StandardCharsets.UTF_8);
      output.add(emitBytes(logger, content, path + FRAGMENT_EXTENSION));
    }
    output.addAll(emitSelectionInformation(hash, result));
    return output;
  }
}

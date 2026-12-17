/*
 * Copyright 2010 Google Inc.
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

package com.google.gwt.core.ext.linker.impl;

import com.google.gwt.core.ext.LinkerContext;
import com.google.gwt.core.ext.TreeLogger;
import com.google.gwt.core.ext.UnableToCompleteException;
import com.google.gwt.core.ext.linker.ArtifactSet;
import com.google.gwt.core.ext.linker.ConfigurationProperty;
import com.google.gwt.core.ext.linker.LinkerUtils;
import com.google.gwt.core.ext.linker.SelectionProperty;
import com.google.gwt.core.linker.CrossSiteIframeLinker;
import com.google.gwt.core.linker.DirectInstallLinker;
import com.google.gwt.core.linker.IFrameLinker;
import com.google.gwt.core.linker.SingleScriptLinker;
import com.google.gwt.core.linker.XSLinker;

import com.gargoylesoftware.htmlunit.AlertHandler;
import com.gargoylesoftware.htmlunit.FailingHttpStatusCodeException;
import com.gargoylesoftware.htmlunit.MockWebConnection;
import com.gargoylesoftware.htmlunit.Page;
import com.gargoylesoftware.htmlunit.WebClient;

import junit.framework.TestCase;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tests the JavaScript code in the selection script test using HtmlUnit.
 */
public class SelectionScriptJavaScriptTest extends TestCase {
  private static class TestLinkerContext implements LinkerContext {
    private final SortedSet<ConfigurationProperty> properties =
        new TreeSet<>(Comparator.comparing(ConfigurationProperty::getName));

    TestLinkerContext(String name, String value) {
      setProperty("iframe.linker.deferredjs.subdir", "deferredjs");
      if (value != null) {
        setProperty(name, value);
      }
    }

    void setProperty(String name, String value) {
      com.google.gwt.dev.cfg.ConfigurationProperty property =
          new com.google.gwt.dev.cfg.ConfigurationProperty(name, false);
      property.setValue(value);
      properties.add(new StandardConfigurationProperty(property));
    }

    @Override
    public SortedSet<ConfigurationProperty> getConfigurationProperties() {
      return properties;
    }

    @Override
    public String getModuleFunctionName() {
      return "test_Module";
    }

    @Override
    public long getModuleLastModified() {
      return 0;
    }

    @Override
    public String getModuleName() {
      return TEST_MODULE_NAME;
    }

    @Override
    public SortedSet<SelectionProperty> getProperties() {
      return new TreeSet<>();
    }

    @Override
    public boolean isOutputCompact() {
      return false;
    }

    @Override
    public String optimizeJavaScript(TreeLogger logger, String jsProgram) {
      return jsProgram;
    }
  }

  private static String TEST_MODULE_NAME = "test.Module";

  /**
   * Return script code that includes the definition of computeScriptBase(),
   * most of the variables it needs to run, and a call to the function. It
   * assumes that the metaProps variable is already in scope.
   */
  private static String loadComputeScriptBase() throws IOException {
    StringBuilder code = new StringBuilder();
    code.append("var base = \"\", $doc=document;\n");
    code.append("__gwt_getMetaProperty = function(name) { "
                 + "var value = metaProps[name];"
                 + "return (value == null) ? null : value; }");
    code.append(LinkerUtils.readClasspathFileAsString(SelectionScriptLinker.COMPUTE_SCRIPT_BASE_JS));
    code.append("computeScriptBase();\n");
    return code.toString();
  }

  /**
   * Return script code that includes the definition of processMetas(), all
   * variables it needs to run, and a call to the function.
   */
  private static String loadProcessMetas() throws IOException {
    StringBuilder code = new StringBuilder();
    code.append("var metaProps = { }, propertyErrorFunc, onLoadErrorFunc;\n");
    code.append(LinkerUtils.readClasspathFileAsString(SelectionScriptLinker.PROCESS_METAS_JS));
    code.append("processMetas();\n");
    return code.toString().replaceAll("__MODULE_NAME__", TEST_MODULE_NAME);
  }

  public void testStrictBootstrap() throws Exception {
    SelectionScriptLinker linker = new CrossSiteIframeLinker() {
      @Override
      protected String getJsInstallScript(LinkerContext context) {
        // Stop before fetching a permutation, after permutation selection.
        return "function installScript() {"
            + "alert(__gwt_getMetaProperty('ordinary'));"
            + "try { undeclaredStrictProbe = 1; } catch (e) { alert(e.name); }"
            + "}";
      }
    };
    ArtifactSet artifacts = new ArtifactSet();
    artifacts.add(new SelectionInformation("strong", 0, new TreeMap<>()));
    SelectionScriptLinker.permutationsUtil.setupPermutationsMap(artifacts);
    String bootstrap = linker.generateSelectionScript(TreeLogger.NULL,
        new TestLinkerContext("xsiframe.strictMode", "true"), artifacts);
    String page = makeHostPage("<meta name='gwt:property' content='ordinary=value'>");
    assertEquals(Arrays.asList("value", "ReferenceError", "undefined", "undefined"),
        loadPage(page, bootstrap + "\nalert(typeof window.__gwt_getMetaProperty);"
            + "alert(typeof window.__gwt_isKnownPropertyValue);"));
    assertTrue(bootstrap.startsWith("\"use strict\";"));
  }

  public void testStrictFragments() throws Exception {
    SelectionScriptLinker linker = new DirectInstallLinker();
    String directive = "\"use strict\";";
    for (String setting : Arrays.asList(null, "false", "true")) {
      boolean strict = "true".equals(setting);
      LinkerContext context = new TestLinkerContext("xsiframe.strictMode", setting);
      ArtifactSet artifacts = new ArtifactSet();
      SelectionScriptLinker.permutationsUtil.setupPermutationsMap(artifacts);
      String bootstrap = linker.generateSelectionScript(TreeLogger.NULL, context, artifacts);
      assertEquals(strict, bootstrap.startsWith(directive));
      String primary = linker.generatePrimaryFragmentString(
          TreeLogger.NULL, context, null, "start();", 2, artifacts);
      assertEquals(strict, primary.startsWith(directive));
      String deferred = linker.generateDeferredFragment(
          TreeLogger.NULL, context, 1, "resume();", artifacts, null);
      assertEquals(strict, deferred.startsWith(directive));
      String capture = "var $wnd = {test_Module:{runAsyncCallback1:function(code) {"
          + "alert(code.indexOf('\"use strict\";') === 0);}}};";
      assertEquals(Collections.singletonList(String.valueOf(strict)),
          loadPage(makeHostPage(""), capture + deferred));
    }
  }

  public void testStrictScriptChunks() throws Exception {
    SelectionScriptLinker linker = new CrossSiteIframeLinker();
    TestLinkerContext context = new TestLinkerContext("xsiframe.strictMode", "true");
    context.setProperty("installCode", "true");
    String script = "start();" + linker.getScriptChunkSeparator(TreeLogger.NULL, context)
        + "resume();";
    String primary = linker.generatePrimaryFragmentString(
        TreeLogger.NULL, context, null, script, 1, new ArtifactSet());
    assertTrue(primary.startsWith("\"use strict\";"));
    String capture = "var test_Module = {onScriptDownloaded:function(chunks) {"
        + "chunks.forEach(function(code) { alert(code.indexOf('\"use strict\";') === 0); });}};";
    assertEquals(Arrays.asList("true", "true"), loadPage(makeHostPage(""), capture + primary));
  }

  public void testGeneratedMetaErrorHandlersDefault() throws Exception {
    for (SelectionScriptLinker linker : createMetaErrorHandlerLinkers()) {
      assertGeneratedMetaBehavior(linker, null, "", true, false);
    }
  }

  public void testGeneratedMetaErrorHandlersDisabled() throws Exception {
    for (SelectionScriptLinker linker : createMetaErrorHandlerLinkers()) {
      assertGeneratedMetaBehavior(linker, "false", "", true, false);
    }
  }

  public void testGeneratedMetaErrorHandlersEnabled() throws Exception {
    for (SelectionScriptLinker linker : createMetaErrorHandlerLinkers()) {
      assertGeneratedMetaBehavior(linker, "true", "", true, true);
    }
  }

  public void testGeneratedMetaErrorHandlersInvalidValue() throws Exception {
    for (SelectionScriptLinker linker : createMetaErrorHandlerLinkers()) {
      SelectionScriptLinker.permutationsUtil.setupPermutationsMap(new ArtifactSet());
      try {
        linker.generateSelectionScript(TreeLogger.NULL,
            new TestLinkerContext("gwt.enableMetaErrorHandlers", "unexpected"),
            new ArtifactSet());
        fail("Expected an invalid configuration error for " + linker.getDescription());
      } catch (UnableToCompleteException expected) {
        // An invalid value must not silently select a different behavior.
      }
    }
  }

  public void testGeneratedModuleSpecificMetaErrorHandlers() throws Exception {
    for (SelectionScriptLinker linker : Arrays.asList(
        new CrossSiteIframeLinker(), new IFrameLinker(), new XSLinker())) {
      assertGeneratedMetaBehavior(linker, "true", TEST_MODULE_NAME + "::", true, true);
      assertGeneratedMetaBehavior(linker, "false", TEST_MODULE_NAME + "::", true, false);
      assertGeneratedMetaBehavior(linker, "true", "another.Module::", false, false);
    }
  }

  /**
   * Test a meta tag specifying a base for this module
   */
  public void testModuleSpecificMetas1() throws IOException {
    StringBuilder metas = new StringBuilder();
    metas.append("<meta name=\"" + TEST_MODULE_NAME
        + "::gwt:property\" content=\"baseUrl=http://new/base\">\n");

    StringBuilder testCode = new StringBuilder();
    testCode.append(loadProcessMetas());
    testCode.append("alert('baseUrl='+metaProps['baseUrl']);\n");

    List<String> alerts = loadPage(makeHostPage(metas), testCode);

    assertEquals(1, alerts.size());
    assertEquals("baseUrl=http://new/base", alerts.get(0));
  }

  /**
   * Test a meta tag specifying a base for a different module.
   */
  public void testModuleSpecificMetas2() throws IOException {
    StringBuilder metas = new StringBuilder();
    metas.append("<meta name=\"some.other.module::gwt:property\" content=\"baseUrl=http://new/base\">\n");

    StringBuilder testCode = new StringBuilder();
    testCode.append(loadProcessMetas());
    testCode.append("alert('baseUrl='+metaProps['baseUrl']);\n");

    List<String> alerts = loadPage(makeHostPage(metas), testCode);

    assertEquals(1, alerts.size());
    assertEquals("baseUrl=undefined", alerts.get(0));
  }

  /**
   * Test that all the meta tags are extracted.
   */
  public void testProcessMetas() throws FailingHttpStatusCodeException,
      MalformedURLException, IOException {
    StringBuilder metas = new StringBuilder();
    metas.append("<meta name=\"gwt:property\" content=\"baseUrl=http://new/base\">\n");
    metas.append("<meta name=\"gwt:property\" content=\"novalue\">\n");
    metas.append("<meta name=\"gwt:onPropertyErrorFn\" content=\"function() { alert('custom prop error called');}\"}>\n");
    metas.append("<meta name=\"gwt:onLoadErrorFn\" content=\"function() { alert('custom onLoad error called');}\">\n");

    StringBuilder testCode = new StringBuilder();
    testCode.append(loadProcessMetas());
    testCode.append("alert('baseUrl='+metaProps['baseUrl']);\n");
    testCode.append("alert('novalue='+metaProps['novalue']);\n");
    testCode.append("alert('absent='+metaProps['absent']);\n");
    testCode.append("propertyErrorFunc();\n");
    testCode.append("onLoadErrorFunc();\n");

    List<String> alerts = loadPage(makeHostPage(metas), testCode);

    assertEquals(5, alerts.size());
    Iterator<String> alertsIter = alerts.iterator();
    assertEquals("baseUrl=http://new/base", alertsIter.next());
    assertEquals("novalue=", alertsIter.next());
    assertEquals("absent=undefined", alertsIter.next());
    assertEquals("custom prop error called", alertsIter.next());
    assertEquals("custom onLoad error called", alertsIter.next());
  }

  /**
   * Test the default href
   */
  public void testDefault() throws IOException {
    StringBuilder testCode = new StringBuilder();
    testCode.append("var metaProps = { };\n");
    testCode.append("function isBodyLoaded() { return true; }\n");
    testCode.append(loadComputeScriptBase());
    testCode.append("alert('base='+base);\n");

    List<String> alerts = loadPage(makeHostPage(""), testCode);

    assertEquals(1, alerts.size());
    assertEquals("base=http://foo.test/", alerts.get(0));
  }

  /**
   * Test the script base with no meta properties.
   */
  public void testScriptBase() throws IOException {
    StringBuilder testCode = new StringBuilder();
    testCode.append("var metaProps = { };\n");
    testCode.append("function isBodyLoaded() { return false; }\n");
    testCode.append(loadComputeScriptBase());
    testCode.append("alert('base='+base);\n");

    List<String> alerts = loadPage(makeHostPage(""), testCode);

    assertEquals(1, alerts.size());
    assertEquals("base=http://foo.test/foo/", alerts.get(0));
  }

  /**
   * Test getting the base URL from a meta property with an absolute URL
   */
  public void testScriptBaseFromMetas() throws IOException {
    StringBuilder testCode = new StringBuilder();
    testCode.append("var metaProps = { baseUrl : \"http://static.test/fromMetaTag/\" };\n");
    testCode.append(loadComputeScriptBase());
    testCode.append("alert('base='+base);\n");

    List<String> alerts = loadPage(makeHostPage(""), testCode);

    assertEquals(1, alerts.size());
    assertEquals("base=http://static.test/fromMetaTag/", alerts.get(0));
  }

  /**
   * Test getting the base URL from a meta property with a relative URL
   */
  public void testRelativeScriptBaseFromMetas() throws IOException {
    StringBuilder testCode = new StringBuilder();
    testCode.append("var metaProps = { baseUrl : \"fromMeta/tag/\" };\n");
    testCode.append(loadComputeScriptBase());
    testCode.append("alert('base='+base);\n");

    List<String> alerts = loadPage(makeHostPage(""), testCode);

    assertEquals(1, alerts.size());
    assertEquals("base=http://foo.test/fromMeta/tag/", alerts.get(0));
  }

  /**
   * Test the script base logic for an inlined selection script.
   */
  public void testScriptBaseForInlined() throws IOException {
    StringBuilder hostPage = new StringBuilder();
    hostPage.append("<html><head>\n");
    hostPage.append("<script lang=\"javascript\"><!--\n");
    hostPage.append("var metaProps = { }\n");
    hostPage.append(loadComputeScriptBase());
    hostPage.append("alert('base='+base);\n");
    hostPage.append("--></script>\n");

    List<String> alerts = loadPage(hostPage.toString(), "");

    assertEquals(1, alerts.size());
    assertEquals("base=http://foo.test/", alerts.get(0));
  }

  /**
   * Test getting a the base URL from the HTML base tag
   */
  public void testScriptBaseFromBaseTag() throws IOException {
    StringBuilder hostPage = new StringBuilder();
    hostPage.append("<html><head>\n");
    hostPage.append("<base href=\"http://static.test/fromBaseTag/\">\n");
    hostPage.append("<script lang=\"javascript\"><!--\n");
    hostPage.append("var metaProps = { }\n");
    hostPage.append(loadComputeScriptBase());
    hostPage.append("alert('base='+base);\n");
    hostPage.append("--></script>\n");

    List<String> alerts = loadPage(hostPage.toString(), "");

    assertEquals(1, alerts.size());
    assertEquals("base=http://static.test/fromBaseTag/", alerts.get(0));
  }

  /**
   * Test the script base logic for an inlined selection script.
   */
  public void testNocacheJsTag() throws IOException {
    StringBuilder hostPage = new StringBuilder();
    hostPage.append("<html><head>\n");
    hostPage.append("<script lang='javascript' type='application/javascript' ");
    hostPage.append("src='from/nocache/__MODULE_NAME__.nocache.js'></script>\n");
    hostPage.append("<script lang=\"javascript\"><!--\n");
    hostPage.append("var metaProps = { }\n");
    hostPage.append(loadComputeScriptBase());
    hostPage.append("alert('base='+base);\n");
    hostPage.append("--></script>\n");

    List<String> alerts = loadPage(hostPage.toString(), "");

    assertEquals(1, alerts.size());
    assertEquals("base=http://foo.test/from/nocache/", alerts.get(0));
  }

  private void assertGeneratedMetaBehavior(SelectionScriptLinker linker, String setting,
      String prefix, boolean hasProperties, boolean hasHandlers) throws Exception {
    ArtifactSet artifacts = new ArtifactSet();
    SelectionScriptLinker.permutationsUtil.setupPermutationsMap(artifacts);
    String generated = linker.generateSelectionScript(TreeLogger.NULL,
        new TestLinkerContext("gwt.enableMetaErrorHandlers", setting), artifacts);

    // Exercise the actual generated metadata helper in the existing offline page fixture.
    Matcher helper = Pattern.compile("(?ms)^([ \\t]*)function processMetas\\(\\) \\{.*?^\\1\\}")
        .matcher(generated);
    assertTrue("Missing metadata helper for " + linker.getDescription(), helper.find());
    boolean enabled = "true".equals(setting);
    assertFalse("Unresolved callback marker for " + linker.getDescription(),
        generated.contains("__META_ERROR_HANDLERS_"));
    assertEquals("Property callback branch for " + linker.getDescription(), enabled,
        helper.group().contains("gwt:onPropertyErrorFn"));
    assertEquals("Load callback branch for " + linker.getDescription(), enabled,
        helper.group().contains("gwt:onLoadErrorFn"));
    assertEquals("Callback evaluation for " + linker.getDescription(), enabled,
        helper.group().contains("eval("));
    StringBuilder code = new StringBuilder();
    code.append("var metaProps={}, propertyErrorFunc, onLoadErrorFunc;");
    code.append("var $doc=document, __propertyErrorFunction, test_Module={};");
    code.append("var __gwt_getMetaProperty=function(name){return metaProps[name];};");
    code.append(helper.group()).append("\nprocessMetas();\n");
    code.append("alert('ordinary='+(__gwt_getMetaProperty('ordinary') || 'absent'));");
    code.append("alert('empty='+(__gwt_getMetaProperty('empty') === ''));");
    code.append("var propertyHandler=__propertyErrorFunction || propertyErrorFunc;");
    code.append("var loadHandler=test_Module.__errFn || onLoadErrorFunc;");
    code.append("alert('propertyHandler='+typeof propertyHandler);");
    code.append("alert('loadHandler='+typeof loadHandler);");
    code.append("if (propertyHandler) propertyHandler(); if (loadHandler) loadHandler();");

    StringBuilder metas = new StringBuilder();
    metas.append("<meta name=\"").append(prefix)
        .append("gwt:property\" content=\"ordinary=value\">\n");
    metas.append("<meta name=\"").append(prefix)
        .append("gwt:property\" content=\"empty\">\n");
    metas.append("<meta name=\"").append(prefix).append("gwt:onPropertyErrorFn\" ")
        .append("content=\"function(){alert('property callback');}\">\n");
    metas.append("<meta name=\"").append(prefix).append("gwt:onLoadErrorFn\" ")
        .append("content=\"function(){alert('load callback');}\">\n");

    List<String> expected = new ArrayList<>();
    expected.add("ordinary=" + (hasProperties ? "value" : "absent"));
    expected.add("empty=" + hasProperties);
    expected.add("propertyHandler=" + (hasHandlers ? "function" : "undefined"));
    expected.add("loadHandler=" + (hasHandlers ? "function" : "undefined"));
    if (hasHandlers) {
      expected.add("property callback");
      expected.add("load callback");
    }
    assertEquals(linker.getDescription() + " setting=" + setting + " prefix=" + prefix,
        expected, loadPage(makeHostPage(metas), code));
  }

  private List<SelectionScriptLinker> createMetaErrorHandlerLinkers() {
    return Arrays.asList(new CrossSiteIframeLinker(), new IFrameLinker(), new XSLinker(),
        new SingleScriptLinker(), new HostedModeLinker());
  }

  /**
   * Load a page and return all alerts that it generates.
   */
  private List<String> loadPage(String hostPage, CharSequence testScript)
      throws FailingHttpStatusCodeException, MalformedURLException, IOException {
    WebClient webClient = new WebClient();

    // Make a mock web connection that can return the host page and the test
    // script
    MockWebConnection webConnection = new MockWebConnection();
    webConnection.setDefaultResponse(hostPage, "text/html");
    webConnection.setResponse(new URL(
        "http://foo.test/foo/test.Module.nocache.js"), testScript.toString(),
        "application/javascript");
    webConnection.setResponse(new URL(
            "http://foo.test/from/nocache/__MODULE_NAME__.nocache.js"),
            testScript.toString(),
            "application/javascript");
    webClient.setWebConnection(webConnection);

    final List<String> alerts = new ArrayList<String>();
    webClient.setAlertHandler(new AlertHandler() {
      @Override
      public void handleAlert(Page page, String msg) {
        alerts.add(msg);
      }
    });

    webClient.getPage("http://foo.test/");
    return alerts;
  }

  private String makeHostPage(CharSequence metas) {
    StringBuilder buf = new StringBuilder();
    buf.append("<html><head>\n");
    buf.append(metas);
    buf.append("<script src=\"/foo/test.Module.nocache.js\">\n");
    buf.append("</head></html>");
    return buf.toString();
  }
}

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
package com.google.gwt.dev.util.xml;

import com.google.gwt.core.ext.TreeLogger;

import junit.framework.TestCase;

import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Test for {@link ReflectiveParser}, including that external entities in
 * module XML are never expanded (XXE).
 */
public class ReflectiveParserTest extends TestCase {

  /**
   * Minimal schema mirroring {@code ModuleDefSchema}: a {@code <module>} root
   * with a child element whose text is recorded, like {@code ScriptSchema}.
   * The text schema is nested here so that {@code ReflectiveParser} registers
   * it along with this schema, just as it does for {@code ModuleDefSchema}'s
   * nested schemas.
   */
  public static class TestSchema extends Schema {

    /**
     * Records element text, like {@code ScriptSchema}.
     */
    public static class TextSchema extends Schema {

      private final StringBuilder text = new StringBuilder();

      public String getText() {
        return text.toString();
      }

      @SuppressWarnings("unused") // called reflectively
      public void __text(String text) {
        this.text.append(text);
      }
    }

    private TextSchema child;

    public String getCapturedText() {
      return child == null ? null : child.getText();
    }

    @SuppressWarnings("unused") // called reflectively
    protected Schema __module_begin() {
      return this;
    }

    @SuppressWarnings("unused") // called reflectively
    protected Schema __capture_begin() {
      child = new TextSchema();
      return child;
    }
  }

  /**
   * An external entity in element content must not be expanded: before the
   * fix the file contents reached the schema handler, after it the entity is
   * skipped and the handler sees nothing.
   */
  public void testExternalEntityInContentIsNotExpanded() throws Exception {
    // A file whose contents must never reach the schema handler.
    File secretFile = File.createTempFile("ReflectiveParserTest", ".txt");
    secretFile.deleteOnExit();
    String secret = "XXE_SECRET_" + System.nanoTime();
    Files.write(secretFile.toPath(), secret.getBytes(StandardCharsets.UTF_8));

    String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
        + "<!DOCTYPE module [\n"
        + "  <!ENTITY xxe SYSTEM \"" + secretFile.toURI() + "\">\n"
        + "]>\n"
        + "<module><capture>&xxe;</capture></module>\n";

    TestSchema schema = new TestSchema();
    ReflectiveParser.parse(TreeLogger.NULL, schema, new StringReader(xml));

    assertNotNull(schema.getCapturedText());
    assertFalse("External entity was expanded into element content",
        schema.getCapturedText().contains(secret));
  }

  /**
   * Internal entities (defined in the document itself) must still expand:
   * the fix only blocks external entities, and legitimate module files use
   * DOCTYPE declarations.
   */
  public void testInternalEntityInContentStillExpanded() throws Exception {
    String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
        + "<!DOCTYPE module [\n"
        + "  <!ENTITY greeting \"hello\">\n"
        + "]>\n"
        + "<module><capture>&greeting;</capture></module>\n";

    TestSchema schema = new TestSchema();
    ReflectiveParser.parse(TreeLogger.NULL, schema, new StringReader(xml));

    assertEquals("hello", schema.getCapturedText());
  }
}

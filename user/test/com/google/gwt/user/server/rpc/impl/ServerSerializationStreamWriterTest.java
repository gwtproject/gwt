/*
 * Copyright 2012 Google Inc.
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

package com.google.gwt.user.server.rpc.impl;

import com.google.gwt.dev.json.JsonArray;

import junit.framework.TestCase;

import java.io.StringReader;

/**
 * Tests {@link ServerSerializationStreamWriter}.
 */
public class ServerSerializationStreamWriterTest extends TestCase {

  public void testEscapeString() {
    // Ensure that when using escapeString, a large string is not split into
    // separate nodes like escapeStringSplitNodes does.
    int nodeLength = 0xFFFF * 2;
    StringBuilder firstNodeBuilder = new StringBuilder(nodeLength);
    for (int i = 0; i < nodeLength; i++) {
      firstNodeBuilder.append('1');
    }

    String escaped = ServerSerializationStreamWriter.escapeString(
        firstNodeBuilder.toString());

    assertEquals("\"" + firstNodeBuilder.toString() + "\"", escaped);
  }

  public void testEscapeStringSplitNodes() {
    String escaped = ServerSerializationStreamWriter.escapeStringSplitNodes("test");
    assertEquals("\"test\"", escaped);
  }

  public void testEscapeStringSplitNodes_unicodeEscape() {
    String escaped = ServerSerializationStreamWriter.escapeStringSplitNodes(
        "测试"  // Unicode characters
        + "\"" // JS quote char
        + "\\" // JS escape char
        + '\u2011' // Unicode non-breaking hyphen char
        + (char) 0x8); // Combining spacing mark
    assertEquals(
        "\""
        + "测试" // Unicode characters
        + "\\\"" // JS quote char
        + "\\\\" // JS escape char
        + "\\u2011" // Unicode non-breaking hyphen char
        + "\\b" // Combining spacing mark
        + "\"",
        escaped);
  }

  public void testEscapeStringSplitNodes_over64KB() {
    // String node length limit is 64KB.
    int firstNodeLength = 0xFFFF;
    StringBuilder firstNodeBuilder = new StringBuilder(firstNodeLength);
    for (int i = 0; i < firstNodeLength - 5; i++) {
      firstNodeBuilder.append('1');
    }

    int secondNodeLength = 0xFF;
    StringBuilder secondNodeBuilder = new StringBuilder(secondNodeLength);
    for (int i = 0; i < secondNodeLength; i++) {
      secondNodeBuilder.append('2');
    }

    String escaped = ServerSerializationStreamWriter.escapeStringSplitNodes(
        firstNodeBuilder.toString() + secondNodeBuilder.toString());

    assertEquals(
        "\"" + firstNodeBuilder.toString() + "\"+\"" + secondNodeBuilder.toString() + "\"",
        escaped);
  }

  public void testEscapeStringSplitNodes_over64KBEscaped() {
    // Fill the entire 64KB string, but leave 6 characters for an escaped unicode character added
    // below.
    int firstNodeLength = 0xFFFF;
    StringBuilder firstNodeBuilder = new StringBuilder(firstNodeLength);
    for (int i = 0; i < firstNodeLength - 6; i++) {
      firstNodeBuilder.append('y');
    }
    String firstNodeNoUnicode = firstNodeBuilder.toString();

    // Add a unicode character on the boundary, this should be the last character added to the first
    // node.
    firstNodeBuilder.append('\u2011');

    int secondNodeLength = 0xFF;
    StringBuilder secondNodeBuilder = new StringBuilder(secondNodeLength);
    for (int i = 0; i < secondNodeLength; i++) {
      secondNodeBuilder.append('z');
    }
    String secondNode = secondNodeBuilder.toString();

    String escaped = ServerSerializationStreamWriter.escapeStringSplitNodes(
        firstNodeBuilder.toString() + secondNode);

    assertEquals(
        "\"" + firstNodeNoUnicode + "\\u2011" // first node (including escaped unicode character)
        + "\"+\""
        + secondNode + "\"",  // second node
        escaped);
  }

  public void testWritingRpcVersion8Message() {
    ServerSerializationStreamWriter writer = new ServerSerializationStreamWriter(null, 8);
    writer.writeDouble(Double.NEGATIVE_INFINITY);
    writer.writeDouble(Double.POSITIVE_INFINITY);
    writer.writeDouble(Double.NaN);
    assertEquals("[\"NaN\",\"Infinity\",\"-Infinity\",[],0,8]", writer.toString());
  }

  public void testVersion8LongStringIsJson() throws Exception {
    String longString = repeat('a', 660000);

    // A version 8 payload stays version 8 (and valid JSON) however long its strings are.
    ServerSerializationStreamWriter writer = new ServerSerializationStreamWriter(null, 8);
    writer.writeString(longString);
    String encoded = writer.toString();
    assertEquals("8", readVersion(encoded));
    assertFalse(encoded.contains("\"+\""));

    JsonArray payload = parseStrictJson(encoded);
    JsonArray stringTable = payload.get(payload.getLength() - 3).asArray();
    assertEquals(longString, stringTable.get(0).asString().getString());
  }

  public void testVersion8LargeArrayIsJson() throws Exception {
    int length =
        ServerSerializationStreamWriter.LengthConstrainedArray.MAXIMUM_ARRAY_LENGTH_DEFAULT + 100;

    // A version 8 payload stays version 8 (and valid JSON) however many tokens it has.
    ServerSerializationStreamWriter writer = new ServerSerializationStreamWriter(null, 8);
    for (int i = 0; i < length; i++) {
      writer.writeInt(i);
    }
    String encoded = writer.toString();
    assertEquals("8", readVersion(encoded));
    assertFalse(encoded.contains("concat"));

    // payload tokens + string table + flags + version
    assertEquals(length + 3, parseStrictJson(encoded).getLength());
  }

  public void testVersion8IgnoresLegacyChunkSizeProperties() throws Exception {
    // The chunking system properties only apply to legacy (pre-JSON) payloads.
    String oldChunkSize = System.setProperty("gwt.rpc.maxPayloadChunkSize", "2");
    try {
      ServerSerializationStreamWriter writer = new ServerSerializationStreamWriter(null, 8);
      for (int i = 0; i < 10; i++) {
        writer.writeString("s" + i);
      }
      String encoded = writer.toString();
      assertFalse(encoded.contains("concat"));
      parseStrictJson(encoded);

      // Version 7 still honors the property.
      writer = new ServerSerializationStreamWriter(null, 7);
      for (int i = 0; i < 10; i++) {
        writer.writeString("s" + i);
      }
      assertTrue(writer.toString().contains("].concat(["));
    } finally {
      if (oldChunkSize == null) {
        System.clearProperty("gwt.rpc.maxPayloadChunkSize");
      } else {
        System.setProperty("gwt.rpc.maxPayloadChunkSize", oldChunkSize);
      }
    }
  }

  public void testVersion7LegacyFormatUnchanged() {
    // Legacy clients and servers configured with -Dgwt.rpc.version=7 keep the old encoding.
    ServerSerializationStreamWriter writer = new ServerSerializationStreamWriter(null, 7);
    writer.writeString(repeat('a', 0xFFFF + 10));
    String encoded = writer.toString();
    assertEquals("7", readVersion(encoded));
    assertTrue(encoded.contains("\"+\""));

    int length =
        ServerSerializationStreamWriter.LengthConstrainedArray.MAXIMUM_ARRAY_LENGTH_DEFAULT + 100;
    writer = new ServerSerializationStreamWriter(null, 7);
    for (int i = 0; i < length; i++) {
      writer.writeInt(i);
    }
    encoded = writer.toString();
    assertEquals("7", readVersion(encoded));
    assertTrue(encoded.contains("].concat(["));
  }

  private static JsonArray parseStrictJson(String encoded) throws Exception {
    StringReader reader = new StringReader(encoded);
    JsonArray array = JsonArray.parse(reader);
    assertEquals("trailing data after JSON payload", -1, reader.read());
    return array;
  }

  private static String readVersion(String encoded) {
    return encoded.substring(encoded.lastIndexOf(",") + 1, encoded.lastIndexOf("]"));
  }

  private static String repeat(char c, int count) {
    StringBuilder builder = new StringBuilder(count);
    for (int i = 0; i < count; i++) {
      builder.append(c);
    }
    return builder.toString();
  }

}

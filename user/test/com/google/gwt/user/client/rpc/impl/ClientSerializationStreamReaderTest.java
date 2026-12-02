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

package com.google.gwt.user.client.rpc.impl;

import com.google.gwt.user.client.rpc.SerializationException;

import junit.framework.TestCase;

/**
 * Tests {@link ClientSerializationStreamReader}.
 */
public class ClientSerializationStreamReaderTest extends TestCase {

  public void testRead() throws SerializationException {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    reader.prepareToRead("["
        + "3.5,"  // a double
        + "1,"  // String table index: "one"
        + "3,"  // String table index: "three"
        + "2,"  // String table index: "two"
        + "[\"one\",\"two\",\"three\"],"
        + "0,"  // flags
        + AbstractSerializationStream.SERIALIZATION_STREAM_VERSION  // version
        + "]");

    assertEquals("two", reader.readString());
    assertEquals("three", reader.readString());
    assertEquals("one", reader.readString());
    assertEquals(3.5, reader.readDouble());
  }

  public void testRead_stringConcats() throws SerializationException {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    reader.prepareToRead("["
        + "1,"  // String table index: "onetwothree"
        + "[\"one\"+\"two\"+\"three\"],"
        + "0,"  // flags
        + AbstractSerializationStream.SERIALIZATION_STREAM_VERSION  // version
        + "]");

    assertEquals("onetwothree", reader.readString());
  }

  public void testRead_arrayConcats() throws SerializationException {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    reader.prepareToRead("["
        + "1,"  // String table index: "one"
        + "2"  // String table index: "two"
        + "].concat(["
        + "[\"one\"].concat([\"two\"]),"
        + "0,"  // flags
        + AbstractSerializationStream.SERIALIZATION_STREAM_VERSION  // version
        + "])");

    assertEquals("two", reader.readString());
    assertEquals("one", reader.readString());
  }

  /*
   * Note: this test verifies a issue with the Rhino parser that limits the size of a single string
   * node to 64KB. If this test starts failing, then the Rhino parser may have been fixed to support
   * larger strings and the string concat workaround could be removed.
   */
  public void testRead_stringOver64KB() {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    int stringLength = 0xFFFF;
    StringBuilder builder = new StringBuilder(stringLength);
    for (int i = 0; i < stringLength; i++) {
      builder.append('y');
    }

    // Push the string size over 64KB.
    builder.append('z');

    try {
      reader.prepareToRead("["
          + "1,"  // String table index
          + "[\"" + builder.toString() + "\"],"
          + "0,"  // flags
          + AbstractSerializationStream.SERIALIZATION_STREAM_VERSION  // version
          + "]");
      fail("Expected SerializationException");
    } catch (SerializationException e) {
      // Expected.
    }
  }

  public void testRead_stringOver64KB_concat() throws SerializationException {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    // First node is maximum allowed 64KB.
    int node1Length = 0xFFFF;
    StringBuilder node1Builder = new StringBuilder(node1Length);
    for (int i = 0; i < node1Length; i++) {
      node1Builder.append('y');
    }

    int node2Length = 0xFF;
    StringBuilder node2Builder = new StringBuilder(0xFF);
    for (int i = 0; i < node2Length; i++) {
      node2Builder.append('z');
    }

    reader.prepareToRead("["
        + "1,"  // String table index
        + "[\"" + node1Builder.toString() + "\"+\"" + node2Builder.toString() + "\"],"
        + "0,"  // flags
        + AbstractSerializationStream.SERIALIZATION_STREAM_VERSION  // version
        + "]");

    assertEquals(node1Builder.toString() + node2Builder.toString(), reader.readString());
  }

  public void testReadJson() throws SerializationException {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    reader.prepareToRead("["
        + "\"NaN\","  // a non-finite double, stringified in JSON payloads
        + "true,"  // a boolean
        + "-3.5,"  // a double
        + "\"AAAAAAAAAAB\","  // a long
        + "1,"  // String table index: "one"
        + "2,"  // String table index: "two "
        + "[\"one\",\"two\\u2028\"],"
        + "0,"  // flags
        + AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION  // version
        + "]");

    assertEquals("two ", reader.readString());
    assertEquals("one", reader.readString());
    assertEquals(1L, reader.readLong());
    assertEquals(-3.5, reader.readDouble());
    assertTrue(reader.readBoolean());
    assertTrue(Double.isNaN(reader.readDouble()));
  }

  /*
   * JSON payloads are not parsed by Rhino, so the 64KB string node limit (and with it the need
   * for the server to split strings into JavaScript concatenations) does not apply.
   */
  public void testReadJson_stringOver64KB() throws SerializationException {
    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);

    StringBuilder builder = new StringBuilder();
    for (int i = 0; i < 0xFFFF * 4; i++) {
      builder.append((char) ('a' + (i % 26)));
    }

    reader.prepareToRead("["
        + "1,"  // String table index
        + "[\"" + builder.toString() + "\"],"
        + "0,"  // flags
        + AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION  // version
        + "]");

    assertEquals(builder.toString(), reader.readString());
  }

  public void testReadJson_rejectsJavaScript() {
    String[] notJson = {
        // array concat
        "[1].concat([[\"one\"],0," + AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION
            + "])",
        // string concat
        "[1,[\"o\"+\"ne\"],0," + AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION
            + "]",
        // function call after the payload
        "[1,[\"one\"],0," + AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION
            + "];alert(1)//]",
        // second string table
        "[[\"x\"],1,[\"one\"],0," + AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION
            + "]",
    };
    for (String payload : notJson) {
      ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);
      try {
        reader.prepareToRead(payload);
        fail("Expected SerializationException for " + payload);
      } catch (SerializationException e) {
        // Expected.
      }
    }
  }

  public void testReadJson_roundTripFromServerWriter() throws SerializationException {
    com.google.gwt.user.server.rpc.impl.ServerSerializationStreamWriter writer =
        new com.google.gwt.user.server.rpc.impl.ServerSerializationStreamWriter(null,
            AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION);
    StringBuilder longString = new StringBuilder();
    for (int i = 0; i < 0xFFFF + 0xFF; i++) {
      longString.append(i % 2 == 0 ? '‑' : (char) 0x08);
    }
    int count =
        com.google.gwt.user.server.rpc.impl.ServerSerializationStreamWriter
            .LengthConstrainedArray.MAXIMUM_ARRAY_LENGTH_DEFAULT + 10;
    for (int i = 0; i < count; i++) {
      writer.writeInt(i);
    }
    writer.writeString(longString.toString());
    writer.writeDouble(Double.NEGATIVE_INFINITY);
    writer.writeLong(Long.MIN_VALUE);

    ClientSerializationStreamReader reader = new ClientSerializationStreamReader(null);
    reader.prepareToRead(writer.toString());

    assertEquals(AbstractSerializationStream.SERIALIZATION_STREAM_JSON_VERSION,
        reader.getVersion());
    for (int i = 0; i < count; i++) {
      assertEquals(i, reader.readInt());
    }
    assertEquals(longString.toString(), reader.readString());
    assertEquals(Double.NEGATIVE_INFINITY, reader.readDouble());
    assertEquals(Long.MIN_VALUE, reader.readLong());
  }
}


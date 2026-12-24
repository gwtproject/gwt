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
package com.google.gwt.user.server.rpc;

import junit.framework.TestCase;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Tests for {@link HmacEnhancedClassSignatureHandler}.
 */
public class HmacEnhancedClassSignatureHandlerTest extends TestCase {

  private static ByteBuffer bytes(String value) {
    return ByteBuffer.wrap(value.getBytes(StandardCharsets.US_ASCII)).asReadOnlyBuffer();
  }

  private static byte[] key(int length, int value) {
    byte[] key = new byte[length];
    Arrays.fill(key, (byte) value);
    return key;
  }

  private static String toHex(ByteBuffer buffer) {
    StringBuilder sb = new StringBuilder();
    while (buffer.hasRemaining()) {
      sb.append(String.format("%02x", buffer.get()));
    }
    return sb.toString();
  }

  /**
   * RFC 4231, test case 6, which has a key that is longer than 32 bytes.
   */
  public void testKnownSignature() {
    EnhancedClassSignatureHandler handler =
        new HmacEnhancedClassSignatureHandler(key(131, 0xaa));
    ByteBuffer signature =
        handler.sign(bytes("Test Using Larger Than Block-Size Key - Hash Key First"));
    assertEquals("60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54",
        toHex(signature));
  }

  public void testVerify() {
    EnhancedClassSignatureHandler handler = new HmacEnhancedClassSignatureHandler();
    ByteBuffer data = bytes("data");
    ByteBuffer signature = handler.sign(data);

    assertTrue(handler.verify(data, signature));
    // Buffers are not consumed
    assertTrue(handler.verify(data, signature));

    assertFalse(handler.verify(bytes("Data"), signature));
    assertFalse(handler.verify(bytes("data2"), signature));
    assertFalse(handler.verify(data, ByteBuffer.allocate(0)));
    assertFalse(handler.verify(data, ByteBuffer.allocate(32)));

    ByteBuffer truncated = signature.duplicate();
    truncated.limit(31);
    assertFalse(handler.verify(data, truncated));
  }

  public void testKeys() {
    ByteBuffer data = bytes("data");
    ByteBuffer signature = new HmacEnhancedClassSignatureHandler(key(32, 1)).sign(data);

    assertTrue(new HmacEnhancedClassSignatureHandler(key(32, 1)).verify(data, signature));
    assertFalse(new HmacEnhancedClassSignatureHandler(key(32, 2)).verify(data, signature));

    // Each handler that is created without a key has its own
    signature = new HmacEnhancedClassSignatureHandler().sign(data);
    assertFalse(new HmacEnhancedClassSignatureHandler().verify(data, signature));
  }

  public void testShortKey() {
    try {
      new HmacEnhancedClassSignatureHandler(key(31, 1));
      fail("Expected IllegalArgumentException");
    } catch (IllegalArgumentException e) {
      // expected
    }
  }
}

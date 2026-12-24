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

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * An {@link EnhancedClassSignatureHandler} that uses HMAC-SHA256 with a single secret key.
 * <p>
 * All services that exchange the same enhanced objects need the same key, so a web application
 * should normally create one instance and return it from each of its servlets.
 */
public final class HmacEnhancedClassSignatureHandler implements EnhancedClassSignatureHandler {

  private static final String ALGORITHM = "HmacSHA256";

  /**
   * The length of the output of SHA-256, which is the shortest key that RFC 2104 recommends.
   */
  private static final int MIN_KEY_BYTES = 32;

  private static byte[] createRandomKey() {
    byte[] key = new byte[MIN_KEY_BYTES];
    new SecureRandom().nextBytes(key);
    return key;
  }

  private final SecretKey key;

  /**
   * Creates a handler with a random key that is only kept in memory. Data that was signed before a
   * restart, or by another server, will be rejected, and clients will then see an
   * {@link com.google.gwt.user.client.rpc.IncompatibleRemoteServiceException}.
   */
  public HmacEnhancedClassSignatureHandler() {
    this(createRandomKey());
  }

  /**
   * Creates a handler with the given key, for applications that run on more than one server or that
   * must accept data from before a restart. The key must be random, must be kept secret, and should
   * not be used for anything else.
   *
   * @param key the secret key, at least 32 bytes long
   */
  public HmacEnhancedClassSignatureHandler(byte[] key) {
    if (key.length < MIN_KEY_BYTES) {
      throw new IllegalArgumentException("The key must be at least " + MIN_KEY_BYTES
          + " bytes long, but it has " + key.length);
    }
    this.key = new SecretKeySpec(key, ALGORITHM);
  }

  @Override
  public ByteBuffer sign(ByteBuffer data) {
    return ByteBuffer.wrap(computeHmac(data));
  }

  @Override
  public boolean verify(ByteBuffer data, ByteBuffer signature) {
    byte[] received = new byte[signature.remaining()];
    signature.duplicate().get(received);
    return MessageDigest.isEqual(computeHmac(data), received);
  }

  private byte[] computeHmac(ByteBuffer data) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      mac.update(data.duplicate());
      return mac.doFinal();
    } catch (GeneralSecurityException e) {
      // Every Java platform is required to support HmacSHA256
      throw new IllegalStateException(e);
    }
  }
}

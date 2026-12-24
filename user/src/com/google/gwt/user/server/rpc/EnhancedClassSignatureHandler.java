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

/**
 * Signs the server-only data of enhanced JPA/JDO classes when it is sent to the client, and checks
 * that signature when the client sends the data back.
 * <p>
 * The fields of an enhanced class that the client does not know about are written with Java
 * serialization, sent to the client as an opaque string, and read again with an
 * {@link java.io.ObjectInputStream} when the object returns to the server. Without a signature, a
 * client can replace that string and have the server deserialize any data it likes. With a
 * signature handler, only data that this application has written is ever passed to the
 * {@code ObjectInputStream}.
 * <p>
 * Applications enable this by overriding
 * {@link RemoteServiceServlet#getEnhancedClassSignatureHandler()}.
 * {@link HmacEnhancedClassSignatureHandler} is an implementation that is sufficient when every
 * server that reads the data can share one secret key. Implement this interface to use something
 * else, such as a private key for each server. The signature is an arbitrary sequence of bytes, so
 * it can also carry an identifier for the key that was used.
 * <p>
 * A signature shows that the application wrote the data for an instance of the same class. It does
 * not show for which instance, for which user, or when, so a client can still return data that it
 * received earlier or as part of another object. It can also leave the data out, as it does for
 * objects that were created on the client. An implementation can cover more than the given data,
 * for example a user id or an expiry time.
 * <p>
 * Implementations must be safe for use by multiple threads.
 */
public interface EnhancedClassSignatureHandler {

  /**
   * Returns a signature for the given data. The signature will be visible to the client.
   *
   * @param data a read-only buffer with the data to sign
   * @return the signature, from the buffer's position to its limit
   */
  ByteBuffer sign(ByteBuffer data);

  /**
   * Checks a signature that was received from a client. Neither parameter can be trusted before
   * this method returns {@code true}. Implementations that compute the expected signature should
   * compare it in constant time, see {@link java.security.MessageDigest#isEqual}.
   *
   * @param data a read-only buffer with the data that was supposedly signed
   * @param signature a read-only buffer with the signature to check, which may have any length
   * @return {@code true} if the signature was created by a trusted {@link #sign(ByteBuffer)} call
   *         for exactly this data, {@code false} otherwise
   */
  boolean verify(ByteBuffer data, ByteBuffer signature);
}

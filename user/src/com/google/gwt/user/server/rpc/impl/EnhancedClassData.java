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
package com.google.gwt.user.server.rpc.impl;

import com.google.gwt.user.client.rpc.SerializationException;
import com.google.gwt.user.server.Base64Utils;
import com.google.gwt.user.server.rpc.EnhancedClassSignatureHandler;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Converts the serialized server-only fields of an enhanced class to and from the string that is
 * stored by the client. Without an {@link EnhancedClassSignatureHandler} this is the base64 form of
 * the data. With one, it is the base64 form of the signature, a separator, and the base64 form of
 * the data.
 */
final class EnhancedClassData {

  /**
   * Separates the signature from the data. Not part of the alphabet used by {@link Base64Utils}.
   */
  private static final char SIGNATURE_SEPARATOR = '.';

  /**
   * Decodes a string that was received from a client, and checks its signature if there is a
   * signature handler.
   *
   * @param instanceClass the class that declares the fields
   * @param encodedData the string from the client
   * @param signatureHandler the handler to check the signature with, or null if data is not signed
   * @return the serialized fields
   * @throws SerializationException if the data is not signed correctly
   */
  static byte[] decode(Class<?> instanceClass, String encodedData,
      EnhancedClassSignatureHandler signatureHandler) throws SerializationException {
    if (signatureHandler == null) {
      return Base64Utils.fromBase64(encodedData);
    }

    int separator = encodedData.indexOf(SIGNATURE_SEPARATOR);
    int dataStart = separator + 1;
    if (separator < 0 || separator % 4 != 0 || (encodedData.length() - dataStart) % 4 != 0) {
      throw invalidSignature(instanceClass);
    }

    byte[] signature;
    byte[] serializedData;
    try {
      signature = Base64Utils.fromBase64(encodedData.substring(0, separator));
      serializedData = Base64Utils.fromBase64(encodedData.substring(dataStart));
    } catch (IndexOutOfBoundsException e) {
      // Contains characters that are not base64
      throw invalidSignature(instanceClass);
    }
    if (!signatureHandler.verify(getSignedData(instanceClass, serializedData),
        ByteBuffer.wrap(signature).asReadOnlyBuffer())) {
      throw invalidSignature(instanceClass);
    }
    return serializedData;
  }

  /**
   * Encodes serialized fields as a string for the client, and signs them if there is a signature
   * handler.
   *
   * @param instanceClass the class that declares the fields
   * @param serializedData the serialized fields
   * @param signatureHandler the handler to sign the data with, or null to not sign it
   * @return the string to send to the client
   */
  static String encode(Class<?> instanceClass, byte[] serializedData,
      EnhancedClassSignatureHandler signatureHandler) {
    String encodedData = Base64Utils.toBase64(serializedData);
    if (signatureHandler == null) {
      return encodedData;
    }

    ByteBuffer signature = signatureHandler.sign(getSignedData(instanceClass, serializedData));
    byte[] signatureBytes = new byte[signature.remaining()];
    // The handler may keep the buffer, so don't change its position
    signature.duplicate().get(signatureBytes);
    return Base64Utils.toBase64(signatureBytes) + SIGNATURE_SEPARATOR + encodedData;
  }

  /**
   * Returns the bytes to sign. The class name is included so that the data of one class is not
   * accepted for another class with fields of the same name.
   */
  private static ByteBuffer getSignedData(Class<?> instanceClass, byte[] serializedData) {
    try {
      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      DataOutputStream dos = new DataOutputStream(baos);
      // Starts with the length of the name, so the name and the data can't be confused
      dos.writeUTF(instanceClass.getName());
      dos.write(serializedData);
      return ByteBuffer.wrap(baos.toByteArray()).asReadOnlyBuffer();
    } catch (IOException e) {
      // Not possible when writing to a byte array
      throw new IllegalStateException(e);
    }
  }

  private static SerializationException invalidSignature(Class<?> instanceClass) {
    return new SerializationException("The server-only data of the enhanced class "
        + instanceClass.getName() + " does not have a valid signature");
  }

  private EnhancedClassData() {
  }
}

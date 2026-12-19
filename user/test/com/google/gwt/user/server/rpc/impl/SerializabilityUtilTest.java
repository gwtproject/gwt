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

import com.google.gwt.user.client.rpc.IsSerializable;
import com.google.gwt.user.server.rpc.SerializationPolicy;

import junit.framework.TestCase;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Tests for the {@link SerializabilityUtil} class.
 */
public class SerializabilityUtilTest extends TestCase {

  static class HasFinalField implements IsSerializable {
    final int finalField = 1;
    int plainField;
  }

  /**
   * The field list decides what {@link ServerSerializationStreamReader} writes into an
   * instance, so a policy that leaves final fields out must not pick up the list computed
   * for a policy that includes them, whichever policy is seen first.
   */
  public void testSerializableFieldsFollowTheFinalFieldPolicy() {
    assertEquals("plainField", serializableFieldNames(policy(false)));
    assertEquals("finalField plainField", serializableFieldNames(policy(true)));
    assertEquals("plainField", serializableFieldNames(policy(false)));
  }

  /**
   * The signature guards the client's view of a type against the server's, and that view
   * differs between policies, so the two must not share a signature.
   */
  public void testSignatureFollowsTheFinalFieldPolicy() {
    String withFinalFields =
        SerializabilityUtil.getSerializationSignature(HasFinalField.class, policy(true));
    String withoutFinalFields =
        SerializabilityUtil.getSerializationSignature(HasFinalField.class, policy(false));
    assertFalse("signature is the same with and without final fields",
        withFinalFields.equals(withoutFinalFields));
  }

  private static SerializationPolicy policy(boolean serializeFinalFields) {
    Map<Class<?>, Boolean> whitelist = new HashMap<Class<?>, Boolean>();
    whitelist.put(HasFinalField.class, Boolean.TRUE);
    return new StandardSerializationPolicy(whitelist, whitelist,
        Collections.<Class<?>, String>emptyMap(), null, serializeFinalFields);
  }

  private static String serializableFieldNames(SerializationPolicy policy) {
    StringBuilder names = new StringBuilder();
    for (Field field
        : SerializabilityUtil.applyFieldSerializationPolicy(HasFinalField.class, policy)) {
      if (names.length() > 0) {
        names.append(' ');
      }
      names.append(field.getName());
    }
    return names.toString();
  }
}

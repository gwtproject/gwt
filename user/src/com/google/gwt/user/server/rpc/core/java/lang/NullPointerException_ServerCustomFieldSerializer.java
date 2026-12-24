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
package com.google.gwt.user.server.rpc.core.java.lang;

import com.google.gwt.user.client.rpc.SerializationException;
import com.google.gwt.user.client.rpc.SerializationStreamReader;
import com.google.gwt.user.client.rpc.SerializationStreamWriter;
import com.google.gwt.user.client.rpc.core.java.lang.NullPointerException_CustomFieldSerializer;
import com.google.gwt.user.server.rpc.ServerCustomFieldSerializer;
import com.google.gwt.user.server.rpc.impl.DequeMap;
import com.google.gwt.user.server.rpc.impl.ServerSerializationStreamReader;

import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;

/**
 * Server-side custom field serializer for {@link NullPointerException}.
 *
 * <p>The client serializer reads the cause with a bare {@code readObject()}
 * and casts it to {@link Throwable}, so a request that substitutes another
 * type fails with an uncaught {@link ClassCastException} instead of a clean
 * serialization error.
 */
public final class NullPointerException_ServerCustomFieldSerializer
    extends ServerCustomFieldSerializer<NullPointerException> {

  public static NullPointerException instantiate(SerializationStreamReader streamReader)
      throws SerializationException {
    return NullPointerException_CustomFieldSerializer.instantiate(streamReader);
  }

  @Override
  public boolean hasCustomInstantiateInstance() {
    return true;
  }

  @Override
  public NullPointerException instantiateInstance(SerializationStreamReader streamReader)
      throws SerializationException {
    return instantiate(streamReader);
  }

  @Override
  public NullPointerException instantiateInstance(ServerSerializationStreamReader streamReader,
      Type[] expectedParameterTypes, DequeMap<TypeVariable<?>, Type> resolvedTypes)
      throws SerializationException {
    return instantiate(streamReader);
  }

  public static void deserialize(SerializationStreamReader streamReader,
      NullPointerException instance) throws SerializationException {
    Object cause = streamReader.readObject();
    if (cause != null && !(cause instanceof Throwable)) {
      throw new SerializationException(
          "Expected Throwable cause but got " + cause.getClass().getName());
    }
    initCause(instance, (Throwable) cause);
  }

  public static void deserialize(ServerSerializationStreamReader streamReader,
      NullPointerException instance, Type[] expectedParameterTypes,
      DequeMap<TypeVariable<?>, Type> resolvedTypes) throws SerializationException {
    initCause(instance,
        (Throwable) streamReader.readObject(Throwable.class, resolvedTypes));
  }

  private static void initCause(NullPointerException instance, Throwable cause)
      throws SerializationException {
    // initCause(this) throws IllegalArgumentException; a back-reference to
    // the instance itself must be a clean serialization error instead.
    if (cause == instance) {
      throw new SerializationException("NullPointerException cause must not be itself");
    }
    try {
      instance.initCause(cause);
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new SerializationException(e);
    }
  }

  @Override
  public void deserializeInstance(SerializationStreamReader streamReader,
      NullPointerException instance) throws SerializationException {
    deserialize(streamReader, instance);
  }

  @Override
  public void deserializeInstance(ServerSerializationStreamReader streamReader,
      NullPointerException instance, Type[] expectedParameterTypes,
      DequeMap<TypeVariable<?>, Type> resolvedTypes) throws SerializationException {
    deserialize(streamReader, instance, expectedParameterTypes, resolvedTypes);
  }

  @Override
  public void serializeInstance(SerializationStreamWriter streamWriter,
      NullPointerException instance) throws SerializationException {
    NullPointerException_CustomFieldSerializer.serialize(streamWriter, instance);
  }
}

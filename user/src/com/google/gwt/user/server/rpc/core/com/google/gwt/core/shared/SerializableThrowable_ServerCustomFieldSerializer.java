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
package com.google.gwt.user.server.rpc.core.com.google.gwt.core.shared;

import com.google.gwt.core.shared.SerializableThrowable;
import com.google.gwt.user.client.rpc.SerializationException;
import com.google.gwt.user.client.rpc.SerializationStreamReader;
import com.google.gwt.user.client.rpc.SerializationStreamWriter;
import com.google.gwt.user.client.rpc.core.com.google.gwt.core.shared.SerializableThrowable_CustomFieldSerializer;
import com.google.gwt.user.server.rpc.ServerCustomFieldSerializer;
import com.google.gwt.user.server.rpc.impl.DequeMap;
import com.google.gwt.user.server.rpc.impl.ServerSerializationStreamReader;

import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;

/**
 * Server-side custom field serializer for {@link SerializableThrowable}.
 *
 * <p>The client serializer reads the stack trace and the cause with bare
 * {@code readObject()} calls and casts the results, so a request that
 * substitutes another type for either one fails with an uncaught
 * {@link ClassCastException} instead of a clean serialization error. Reading
 * both through the type-checking path (and checking the type on the untyped
 * path, where no expected type is available) rejects a substituted type the
 * same way the other server custom field serializers do.
 */
public final class SerializableThrowable_ServerCustomFieldSerializer
    extends ServerCustomFieldSerializer<SerializableThrowable> {

  public static SerializableThrowable instantiate(SerializationStreamReader streamReader)
      throws SerializationException {
    return SerializableThrowable_CustomFieldSerializer.instantiate(streamReader);
  }

  public static void deserialize(SerializationStreamReader streamReader,
      SerializableThrowable instance) throws SerializationException {
    String type = streamReader.readString();
    boolean typeIsExact = streamReader.readBoolean();
    Object stackTrace = streamReader.readObject();
    if (stackTrace != null && !(stackTrace instanceof StackTraceElement[])) {
      throw new SerializationException(
          "Expected StackTraceElement[] but got " + stackTrace.getClass().getName());
    }
    Object cause = streamReader.readObject();
    if (cause != null && !(cause instanceof Throwable)) {
      throw new SerializationException(
          "Expected Throwable cause but got " + cause.getClass().getName());
    }
    apply(instance, type, typeIsExact,
        (StackTraceElement[]) stackTrace, (Throwable) cause);
  }

  public static void deserialize(ServerSerializationStreamReader streamReader,
      SerializableThrowable instance, Type[] expectedParameterTypes,
      DequeMap<TypeVariable<?>, Type> resolvedTypes) throws SerializationException {
    String type = streamReader.readString();
    boolean typeIsExact = streamReader.readBoolean();
    StackTraceElement[] stackTrace = (StackTraceElement[]) streamReader.readObject(
        StackTraceElement[].class, resolvedTypes);
    Throwable cause = (Throwable) streamReader.readObject(Throwable.class, resolvedTypes);
    apply(instance, type, typeIsExact, stackTrace, cause);
  }

  private static void apply(SerializableThrowable instance, String type, boolean typeIsExact,
      StackTraceElement[] stackTrace, Throwable cause) throws SerializationException {
    // A legitimately serialized throwable always has a non-null stack trace
    // with non-null elements (Throwable.setStackTrace enforces both), and
    // never has itself as its cause. Reject all three here rather than
    // letting setStackTrace/initCause throw NullPointerException or
    // IllegalArgumentException out of the deserializer.
    if (stackTrace == null) {
      throw new SerializationException("SerializableThrowable stack trace must not be null");
    }
    for (StackTraceElement element : stackTrace) {
      if (element == null) {
        throw new SerializationException(
            "SerializableThrowable stack trace must not contain null elements");
      }
    }
    if (cause == instance) {
      throw new SerializationException("SerializableThrowable cause must not be itself");
    }
    instance.setDesignatedType(type, typeIsExact);
    try {
      instance.setStackTrace(stackTrace);
      instance.initCause(cause);
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new SerializationException(e);
    }
  }

  @Override
  public boolean hasCustomInstantiateInstance() {
    return true;
  }

  @Override
  public SerializableThrowable instantiateInstance(SerializationStreamReader streamReader)
      throws SerializationException {
    return instantiate(streamReader);
  }

  @Override
  public SerializableThrowable instantiateInstance(ServerSerializationStreamReader streamReader,
      Type[] expectedParameterTypes, DequeMap<TypeVariable<?>, Type> resolvedTypes)
      throws SerializationException {
    return instantiate(streamReader);
  }

  @Override
  public void deserializeInstance(SerializationStreamReader streamReader,
      SerializableThrowable instance) throws SerializationException {
    deserialize(streamReader, instance);
  }

  @Override
  public void deserializeInstance(ServerSerializationStreamReader streamReader,
      SerializableThrowable instance, Type[] expectedParameterTypes,
      DequeMap<TypeVariable<?>, Type> resolvedTypes) throws SerializationException {
    deserialize(streamReader, instance, expectedParameterTypes, resolvedTypes);
  }

  @Override
  public void serializeInstance(SerializationStreamWriter streamWriter,
      SerializableThrowable instance) throws SerializationException {
    SerializableThrowable_CustomFieldSerializer.serialize(streamWriter, instance);
  }
}

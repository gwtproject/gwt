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
package com.google.gwt.user.server.rpc.core.java.util.logging;

import com.google.gwt.core.shared.SerializableThrowable;
import com.google.gwt.user.client.rpc.SerializationException;
import com.google.gwt.user.client.rpc.SerializationStreamReader;
import com.google.gwt.user.client.rpc.SerializationStreamWriter;
import com.google.gwt.user.client.rpc.core.java.util.logging.LogRecord_CustomFieldSerializer;
import com.google.gwt.user.server.rpc.ServerCustomFieldSerializer;
import com.google.gwt.user.server.rpc.impl.DequeMap;
import com.google.gwt.user.server.rpc.impl.ServerSerializationStreamReader;

import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * Server-side custom field serializer for {@link LogRecord}.
 *
 * <p>The client serializer passes the level name straight to
 * {@link Level#parse(String)} (a null name fails with an uncaught
 * {@link NullPointerException}) and casts the thrown object to
 * {@link SerializableThrowable} after a bare {@code readObject()} (a
 * substituted type fails with an uncaught {@link ClassCastException}).
 * Neither is a clean serialization error.
 */
public final class LogRecord_ServerCustomFieldSerializer
    extends ServerCustomFieldSerializer<LogRecord> {

  public static LogRecord instantiate(SerializationStreamReader streamReader)
      throws SerializationException {
    String levelString = streamReader.readString();
    String msg = streamReader.readString();
    if (levelString == null) {
      throw new SerializationException("LogRecord level must not be null");
    }
    Level level;
    try {
      level = Level.parse(levelString);
    } catch (IllegalArgumentException e) {
      throw new SerializationException("Invalid LogRecord level: " + levelString, e);
    }
    return new LogRecord(level, msg);
  }

  @Override
  public boolean hasCustomInstantiateInstance() {
    return true;
  }

  @Override
  public LogRecord instantiateInstance(SerializationStreamReader streamReader)
      throws SerializationException {
    return instantiate(streamReader);
  }

  @Override
  public LogRecord instantiateInstance(ServerSerializationStreamReader streamReader,
      Type[] expectedParameterTypes, DequeMap<TypeVariable<?>, Type> resolvedTypes)
      throws SerializationException {
    return instantiate(streamReader);
  }

  public static void deserialize(SerializationStreamReader streamReader, LogRecord instance)
      throws SerializationException {
    String loggerName = streamReader.readString();
    long millis = streamReader.readLong();
    Object thrown = streamReader.readObject();
    if (thrown != null && !(thrown instanceof SerializableThrowable)) {
      throw new SerializationException(
          "Expected SerializableThrowable but got " + thrown.getClass().getName());
    }
    instance.setLoggerName(loggerName);
    instance.setMillis(millis);
    instance.setThrown((SerializableThrowable) thrown);
  }

  public static void deserialize(ServerSerializationStreamReader streamReader,
      LogRecord instance, Type[] expectedParameterTypes,
      DequeMap<TypeVariable<?>, Type> resolvedTypes) throws SerializationException {
    String loggerName = streamReader.readString();
    long millis = streamReader.readLong();
    SerializableThrowable thrown = (SerializableThrowable) streamReader.readObject(
        SerializableThrowable.class, resolvedTypes);
    instance.setLoggerName(loggerName);
    instance.setMillis(millis);
    instance.setThrown(thrown);
  }

  @Override
  public void deserializeInstance(SerializationStreamReader streamReader, LogRecord instance)
      throws SerializationException {
    deserialize(streamReader, instance);
  }

  @Override
  public void deserializeInstance(ServerSerializationStreamReader streamReader,
      LogRecord instance, Type[] expectedParameterTypes,
      DequeMap<TypeVariable<?>, Type> resolvedTypes) throws SerializationException {
    deserialize(streamReader, instance, expectedParameterTypes, resolvedTypes);
  }

  @Override
  public void serializeInstance(SerializationStreamWriter streamWriter, LogRecord instance)
      throws SerializationException {
    LogRecord_CustomFieldSerializer.serialize(streamWriter, instance);
  }
}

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

import com.google.gwt.user.client.rpc.IncompatibleRemoteServiceException;
import com.google.gwt.user.client.rpc.RemoteService;
import com.google.gwt.user.client.rpc.SerializationException;
import com.google.gwt.user.server.Base64Utils;
import com.google.gwt.user.server.rpc.impl.SerializabilityUtil;
import com.google.gwt.user.server.rpc.impl.StandardSerializationPolicy;

import junit.framework.TestCase;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tests that the server-only fields of enhanced classes are signed when they are sent to the client
 * and checked when they come back.
 */
public class EnhancedClassSignatureTest extends TestCase {

  /**
   * The service that receives and returns enhanced objects.
   */
  public interface EntityService extends RemoteService {
    Entity save(Entity entity);

    OtherEntity saveOther(OtherEntity entity);
  }

  /**
   * An enhanced class. The client only knows about {@link #name}.
   */
  public static class Entity implements Serializable {
    public String name;
    public Serializable serverOnly;
  }

  /**
   * An enhanced class that has an enhanced superclass, so it is sent with two opaque strings.
   */
  public static class SubEntity extends Entity {
    public String subName;
    public Serializable subServerOnly;
  }

  /**
   * An enhanced class with the same fields as {@link Entity}.
   */
  public static class OtherEntity implements Serializable {
    public String name;
    public Serializable serverOnly;
  }

  /**
   * Stands for any class on the server with a dangerous {@code readObject} method.
   */
  private static class Gadget implements Serializable {
    static boolean deserialized;

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
      in.defaultReadObject();
      deserialized = true;
    }
  }

  private static final HmacEnhancedClassSignatureHandler HANDLER =
      new HmacEnhancedClassSignatureHandler();

  private static final Pattern STRING_LITERAL = Pattern.compile("\"([^\"]*)\"");

  private static final Pattern ESCAPED_CHARACTER =
      Pattern.compile("\\\\(?:x([0-9A-Fa-f]{2})|u([0-9A-Fa-f]{4}))");

  private static SerializationPolicy createPolicy(EnhancedClassSignatureHandler handler) {
    Map<Class<?>, Boolean> whitelist = new HashMap<Class<?>, Boolean>();
    Map<Class<?>, String> typeIds = new HashMap<Class<?>, String>();
    Map<Class<?>, Set<String>> clientFields = new HashMap<Class<?>, Set<String>>();
    whitelist.put(String.class, true);
    for (Class<?> clazz : new Class<?>[] {Entity.class, OtherEntity.class}) {
      whitelist.put(clazz, true);
      typeIds.put(clazz, clazz.getName());
      clientFields.put(clazz, Collections.singleton("name"));
    }
    whitelist.put(SubEntity.class, true);
    typeIds.put(SubEntity.class, SubEntity.class.getName());
    clientFields.put(SubEntity.class, Collections.singleton("subName"));
    return new StandardSerializationPolicy(whitelist, whitelist, typeIds, clientFields, false,
        handler);
  }

  /**
   * Returns the opaque string that a client receives for an entity.
   */
  private static String send(Entity entity, SerializationPolicy policy) throws Exception {
    // The opaque string is written before the fields that the client knows about
    return getStrings(entity, policy).get(1);
  }

  /**
   * Returns the strings that a client receives for an entity: the type name, and then the opaque
   * string and the fields of each class, from the class itself to its superclasses.
   */
  private static List<String> getStrings(Entity entity, SerializationPolicy policy)
      throws Exception {
    Method method = EntityService.class.getMethod("save", Entity.class);
    String response = RPC.encodeResponseForSuccess(method, entity, policy);
    List<String> strings = new ArrayList<String>();
    Matcher matcher = STRING_LITERAL.matcher(response);
    while (matcher.find()) {
      strings.add(unescape(matcher.group(1)));
    }
    return strings;
  }

  private static String unescape(String literal) {
    StringBuffer result = new StringBuffer();
    Matcher matcher = ESCAPED_CHARACTER.matcher(literal);
    while (matcher.find()) {
      String hex = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
      matcher.appendReplacement(result,
          Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(hex, 16))));
    }
    return matcher.appendTail(result).toString();
  }

  /**
   * Decodes the request of a client that sends one object with the given values. All values are
   * strings, because every field that the client knows about is a string.
   */
  private static Object receive(String methodName, Class<?> parameterType, Class<?> type,
      final SerializationPolicy policy, String... values) {
    List<String> strings = new ArrayList<String>(Arrays.asList("http://example.com/module/",
        "12345", EntityService.class.getName(), methodName, getTypeName(parameterType, policy),
        getTypeName(type, policy)));
    // base URL, policy name, interface, method, 1 parameter and its type, type of the object
    StringBuilder tokens = new StringBuilder("1|2|3|4|1|5|6|");
    for (String value : values) {
      if (value != null) {
        strings.add(value);
      }
      tokens.append(value == null ? 0 : strings.size()).append('|');
    }
    StringBuilder request = new StringBuilder("7|0|").append(strings.size()).append('|');
    for (String string : strings) {
      request.append(string).append('|');
    }
    request.append(tokens);

    RPCRequest rpcRequest =
        RPC.decodeRequest(request.toString(), null, new SerializationPolicyProvider() {
          @Override
          public SerializationPolicy getSerializationPolicy(String moduleBaseURL,
              String serializationPolicyStrongName) {
            return policy;
          }
        });
    return rpcRequest.getParameters()[0];
  }

  private static Entity receive(String opaqueData, SerializationPolicy policy) {
    return (Entity) receive("save", Entity.class, Entity.class, policy, opaqueData, "new name");
  }

  private static String getTypeName(Class<?> type, SerializationPolicy policy) {
    return type.getName() + "/" + SerializabilityUtil.getSerializationSignature(type, policy);
  }

  private static byte[] serializeServerOnlyField(Object value) throws IOException {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    ObjectOutputStream oos = new ObjectOutputStream(baos);
    oos.writeInt(1);
    oos.writeObject("serverOnly");
    oos.writeObject(value);
    oos.close();
    return baos.toByteArray();
  }

  private static void assertRejected(String opaqueData, SerializationPolicy policy) {
    try {
      receive(opaqueData, policy);
      fail("Expected IncompatibleRemoteServiceException for " + opaqueData);
    } catch (IncompatibleRemoteServiceException e) {
      assertTrue(e.getCause() instanceof SerializationException);
      assertTrue(e.getMessage(), e.getMessage().contains("signature"));
    }
    assertFalse("Data without a valid signature was deserialized", Gadget.deserialized);
  }

  private Entity entity;

  @Override
  protected void setUp() throws Exception {
    Gadget.deserialized = false;
    entity = new Entity();
    entity.name = "name";
    entity.serverOnly = "server-only value";
  }

  public void testRoundTrip() throws Exception {
    SerializationPolicy policy = createPolicy(HANDLER);
    Entity received = receive(send(entity, policy), policy);
    assertEquals("new name", received.name);
    assertEquals("server-only value", received.serverOnly);
  }

  /**
   * Without a handler, the format is the same as before signatures were supported.
   */
  public void testRoundTripUnsigned() throws Exception {
    SerializationPolicy policy = createPolicy(null);
    String opaqueData = send(entity, policy);
    assertEquals(Base64Utils.toBase64(serializeServerOnlyField("server-only value")), opaqueData);
    assertEquals("server-only value", receive(opaqueData, policy).serverOnly);
  }

  /**
   * Objects that were created on the client have no server-only data.
   */
  public void testCreatedOnClient() {
    Entity received = receive(null, createPolicy(HANDLER));
    assertEquals("new name", received.name);
    assertNull(received.serverOnly);
  }

  public void testForgedDataIsNotDeserialized() throws Exception {
    byte[] forged = serializeServerOnlyField(new Gadget());
    String encodedForged = Base64Utils.toBase64(forged);

    // Shows that the payload works if data is not signed
    receive(encodedForged, createPolicy(null));
    assertTrue(Gadget.deserialized);
    Gadget.deserialized = false;

    SerializationPolicy policy = createPolicy(HANDLER);
    String valid = send(entity, policy);
    String validSignature = valid.substring(0, valid.indexOf('.') + 1);

    // No signature, an empty one, and one for other data
    assertRejected(encodedForged, policy);
    assertRejected("." + encodedForged, policy);
    assertRejected(validSignature + encodedForged, policy);

    // A signature that was created with another key
    HmacEnhancedClassSignatureHandler otherKey = new HmacEnhancedClassSignatureHandler();
    entity.serverOnly = new Gadget();
    assertRejected(send(entity, createPolicy(otherKey)), policy);
  }

  public void testMalformedData() throws Exception {
    SerializationPolicy policy = createPolicy(HANDLER);
    String valid = send(entity, policy);
    String data = valid.substring(valid.indexOf('.') + 1);

    assertRejected("", policy);
    assertRejected(".", policy);
    assertRejected("A" + valid, policy);
    assertRejected(valid + "A", policy);
    assertRejected(valid + "AAAA", policy);
    assertRejected(valid + "." + data, policy);
    assertRejected(data + "." + data, policy);
    assertRejected("\u00e9\u00e9\u00e9\u00e9." + data, policy);
    assertRejected(valid.substring(0, valid.length() - 4), policy);
  }

  public void testDataOfAnotherClass() throws Exception {
    SerializationPolicy policy = createPolicy(HANDLER);
    String opaqueData = send(entity, policy);
    try {
      receive("saveOther", OtherEntity.class, OtherEntity.class, policy, opaqueData, "name");
      fail("Expected IncompatibleRemoteServiceException");
    } catch (IncompatibleRemoteServiceException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("signature"));
    }
  }

  /**
   * The fields of an enhanced superclass are signed separately.
   */
  public void testEnhancedSuperclass() throws Exception {
    SubEntity subEntity = new SubEntity();
    subEntity.name = "name";
    subEntity.serverOnly = "server-only value";
    subEntity.subName = "subName";
    subEntity.subServerOnly = "server-only value of the subclass";
    SerializationPolicy policy = createPolicy(HANDLER);
    List<String> strings = getStrings(subEntity, policy);
    String subData = strings.get(1);
    String superData = strings.get(3);

    SubEntity received = (SubEntity) receive("save", Entity.class, SubEntity.class, policy,
        subData, "new subName", superData, "new name");
    assertEquals("new name", received.name);
    assertEquals("server-only value", received.serverOnly);
    assertEquals("new subName", received.subName);
    assertEquals("server-only value of the subclass", received.subServerOnly);

    try {
      receive("save", Entity.class, SubEntity.class, policy, superData, "new subName", subData,
          "new name");
      fail("Expected IncompatibleRemoteServiceException");
    } catch (IncompatibleRemoteServiceException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("signature"));
    }
  }

  /**
   * Custom handlers get read-only buffers, and may return the same part of a larger buffer again.
   */
  public void testCustomHandler() throws Exception {
    final ByteBuffer constantSignature = ByteBuffer.wrap(new byte[] {1, 2, 3, 4, 5}, 1, 3);
    EnhancedClassSignatureHandler custom = new EnhancedClassSignatureHandler() {
      @Override
      public ByteBuffer sign(ByteBuffer data) {
        assertTrue(data.isReadOnly());
        return constantSignature;
      }

      @Override
      public boolean verify(ByteBuffer data, ByteBuffer signature) {
        assertTrue(data.isReadOnly());
        assertTrue(signature.isReadOnly());
        return signature.equals(ByteBuffer.wrap(new byte[] {2, 3, 4}));
      }
    };
    SerializationPolicy policy = createPolicy(custom);
    String opaqueData = send(entity, policy);
    assertTrue(opaqueData.startsWith(Base64Utils.toBase64(new byte[] {2, 3, 4}) + "."));
    assertEquals(opaqueData, send(entity, policy));
    assertEquals("server-only value", receive(opaqueData, policy).serverOnly);
  }
}

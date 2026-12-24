/*
 * Copyright 2007 Google Inc.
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

import com.google.gwt.user.client.rpc.IsSerializable;
import com.google.gwt.user.client.rpc.SerializationException;

import junit.framework.TestCase;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.Serializable;
import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Enumeration;
import java.util.EventListener;
import java.util.Map;
import java.util.Set;

import javax.servlet.Filter;
import javax.servlet.FilterRegistration;
import javax.servlet.FilterRegistration.Dynamic;
import javax.servlet.RequestDispatcher;
import javax.servlet.Servlet;
import javax.servlet.ServletConfig;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.ServletRegistration;
import javax.servlet.SessionCookieConfig;
import javax.servlet.SessionTrackingMode;
import javax.servlet.descriptor.JspConfigDescriptor;
import javax.servlet.http.HttpServletRequest;

/**
 * Test some of the failure modes associated with
 * {@link RemoteServiceServlet#doGetSerializationPolicy(HttpServletRequest, String, String)}.
 * 
 * TODO: test caching of policies?
 */
public class RemoteServiceServletTest extends TestCase {

  private static class Bar implements Serializable {
  }

  private static class Baz {
  }

  private static class Foo implements IsSerializable {
  }

  private static class MockHttpServletRequestContextPath extends
      MockHttpServletRequest {
    private String contextPath;

    @Override
    public String getContextPath() {
      return contextPath;
    }
  }

  private static class MockServletConfig implements ServletConfig {
    private ServletContext context;

    public MockServletConfig(ServletContext context) {
      this.context = context;
    }

    @Override
    public String getInitParameter(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Enumeration<String> getInitParameterNames() {
      throw new UnsupportedOperationException();
    }

    @Override
    public ServletContext getServletContext() {
      return context;
    }

    @Override
    public String getServletName() {
      return "MockServlet";
    }
  }

  private class MockServletContext implements ServletContext {
    private String messageLogged;

    public MockServletContext() {
    }

    @Override
    public Object getAttribute(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Enumeration<String> getAttributeNames() {
      throw new UnsupportedOperationException();
    }

    @Override
    public ServletContext getContext(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getContextPath() {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getInitParameter(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Enumeration<String> getInitParameterNames() {
      throw new UnsupportedOperationException();
    }

    @Override
    public int getMajorVersion() {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getMimeType(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public int getMinorVersion() {
      throw new UnsupportedOperationException();
    }

    @Override
    public RequestDispatcher getNamedDispatcher(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getRealPath(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public RequestDispatcher getRequestDispatcher(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public URL getResource(String arg0) throws MalformedURLException {
      throw new UnsupportedOperationException();
    }

    @Override
    public InputStream getResourceAsStream(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Set<String> getResourcePaths(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getServerInfo() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Servlet getServlet(String arg0) throws ServletException {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getServletContextName() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Enumeration<String> getServletNames() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Enumeration<Servlet> getServlets() {
      throw new UnsupportedOperationException();
    }

    @Override
    public void log(Exception arg0, String arg1) {
      log(arg1, arg0);
    }

    @Override
    public void log(String arg0) {
      log(arg0, null);
    }

    @Override
    public void log(String arg0, Throwable arg1) {
      messageLogged = arg0;
    }

    @Override
    public void removeAttribute(String arg0) {
    }

    @Override
    public void setAttribute(String arg0, Object arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Dynamic addFilter(String arg0, String arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Dynamic addFilter(String arg0, Filter arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Dynamic addFilter(String arg0, Class<? extends Filter> arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void addListener(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public <T extends EventListener> void addListener(T arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void addListener(Class<? extends EventListener> arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public javax.servlet.ServletRegistration.Dynamic addServlet(String arg0, String arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public javax.servlet.ServletRegistration.Dynamic addServlet(String arg0, Servlet arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public javax.servlet.ServletRegistration.Dynamic addServlet(
        String arg0, Class<? extends Servlet> arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public <T extends Filter> T createFilter(Class<T> arg0) throws ServletException {
      throw new UnsupportedOperationException();
    }

    @Override
    public <T extends EventListener> T createListener(Class<T> arg0) throws ServletException {
      throw new UnsupportedOperationException();
    }

    @Override
    public <T extends Servlet> T createServlet(Class<T> arg0) throws ServletException {
      throw new UnsupportedOperationException();
    }

    @Override
    public void declareRoles(String... arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public ClassLoader getClassLoader() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Set<SessionTrackingMode> getDefaultSessionTrackingModes() {
      throw new UnsupportedOperationException();
    }

    @Override
    public int getEffectiveMajorVersion() {
      throw new UnsupportedOperationException();
    }

    @Override
    public int getEffectiveMinorVersion() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Set<SessionTrackingMode> getEffectiveSessionTrackingModes() {
      throw new UnsupportedOperationException();
    }

    @Override
    public FilterRegistration getFilterRegistration(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Map<String, ? extends FilterRegistration> getFilterRegistrations() {
      throw new UnsupportedOperationException();
    }

    @Override
    public JspConfigDescriptor getJspConfigDescriptor() {
      throw new UnsupportedOperationException();
    }

    @Override
    public ServletRegistration getServletRegistration(String arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Map<String, ? extends ServletRegistration> getServletRegistrations() {
      throw new UnsupportedOperationException();
    }

    @Override
    public SessionCookieConfig getSessionCookieConfig() {
      throw new UnsupportedOperationException();
    }

    @Override
    public boolean setInitParameter(String arg0, String arg1) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void setSessionTrackingModes(Set<SessionTrackingMode> arg0) {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getVirtualServerName() {
      throw new UnsupportedOperationException();
    }
  }

  /**
   * A crafted moduleBaseURL containing ".." segments must not be able to walk
   * out of the module directory when the strong name and file suffix are
   * appended to build the serialization policy resource path.
   */
  public void testDoGetSerializationPolicy_ModuleBaseUrlTraversal()
      throws ServletException {
    final StringBuilder requestedResource = new StringBuilder();
    MockServletContext mockContext = new MockServletContext() {
      @Override
      public InputStream getResourceAsStream(String resource) {
        requestedResource.append(resource);
        return null;
      }
    };
    MockServletConfig mockConfig = new MockServletConfig(mockContext);

    RemoteServiceServlet rss = new RemoteServiceServlet();

    MockHttpServletRequestContextPath mockRequest = new MockHttpServletRequestContextPath();
    rss.init(mockConfig);

    mockRequest.contextPath = "/MyModule";

    SerializationPolicy serializationPolicy = rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/MyModule/../../../secret", "12345");

    // The traversal walks above the context path, so no policy is loaded and
    // the resource path handed to the container never escapes the module dir.
    assertNull(serializationPolicy);
    assertNotNull(mockContext.messageLogged);
    assertFalse("resource path must not contain a traversal segment: "
        + requestedResource, requestedResource.toString().contains(".."));
  }

  public void testDoGetSerializationPolicy_FailToOpenMD5Resource()
      throws ServletException {
    MockServletContext mockContext = new MockServletContext() {
      @Override
      public InputStream getResourceAsStream(String resource) {
        return null;
      }
    };
    MockServletConfig mockConfig = new MockServletConfig(mockContext);

    RemoteServiceServlet rss = new RemoteServiceServlet();

    MockHttpServletRequestContextPath mockRequest = new MockHttpServletRequestContextPath();
    rss.init(mockConfig);

    mockRequest.contextPath = "/MyModule";

    SerializationPolicy serializationPolicy = rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/MyModule", "12345");
    assertNull(serializationPolicy);
    assertNotNull(mockContext.messageLogged);
  }

  /**
   * Test method for
   * {@link com.google.gwt.user.server.rpc.RemoteServiceServlet#doGetSerializationPolicy(javax.servlet.http.HttpServletRequest, java.lang.String, java.lang.String)}.
   * 
   * This method tests that if the module path is in a different context than
   * the RemoteServiceServlet which is processing the request, a message will be
   * logged and null is returned for the SerializationPolicy.
   */
  public void testDoGetSerializationPolicy_ModuleInSeparateServlet()
      throws ServletException {
    MockServletContext mockContext = new MockServletContext();
    MockServletConfig mockConfig = new MockServletConfig(mockContext);

    RemoteServiceServlet rss = new RemoteServiceServlet();

    MockHttpServletRequestContextPath mockRequest = new MockHttpServletRequestContextPath();
    rss.init(mockConfig);

    mockRequest.contextPath = "/foo";
    SerializationPolicy serializationPolicy = rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/MyModule", "");
    assertNotNull(mockContext.messageLogged);
    assertNull(serializationPolicy);
  }

  /**
   * Test method for
   * {@link com.google.gwt.user.server.rpc.RemoteServiceServlet#doGetSerializationPolicy(javax.servlet.http.HttpServletRequest, java.lang.String, java.lang.String)}.
   * 
   * This method tests the success case. The resource exists and is in the same
   * path at the web application.
   */
  public void testDoGetSerializationPolicy_Success() throws ServletException,
      SerializationException {
    final String resourceHash = "12345";
    final String resourcePath = SerializationPolicyLoader.getSerializationPolicyFileName(resourceHash);
    MockServletContext mockContext = new MockServletContext() {
      @Override
      public InputStream getResourceAsStream(String resource) {
        if (resourcePath.equals(resource)) {
          try {
            String payLoad = Foo.class.getName() + ",true\n"
                + Bar.class.getName() + ",false\n";
            return new ByteArrayInputStream(
                payLoad.getBytes(SerializationPolicyLoader.SERIALIZATION_POLICY_FILE_ENCODING));
          } catch (UnsupportedEncodingException e) {
            return null;
          }
        }

        return null;
      }
    };
    MockServletConfig mockConfig = new MockServletConfig(mockContext);

    RemoteServiceServlet rss = new RemoteServiceServlet();

    MockHttpServletRequestContextPath mockRequest = new MockHttpServletRequestContextPath();
    rss.init(mockConfig);

    mockRequest.contextPath = "/MyModule";

    SerializationPolicy serializationPolicy = rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/MyModule", resourceHash);
    assertNotNull(serializationPolicy);

    assertDeserializeFields(serializationPolicy, Foo.class);
    assertValidDeserialize(serializationPolicy, Foo.class);

    assertDeserializeFields(serializationPolicy, Bar.class);
    assertNotValidDeserialize(serializationPolicy, Bar.class);

    assertNotDeserializeFields(serializationPolicy, Baz.class);
    assertNotValidDeserialize(serializationPolicy, Baz.class);
  }

  public void testDoGetSerializationPolicy_StrongNameTraversal()
      throws ServletException {
    final StringBuilder requestedResource = new StringBuilder();
    MockServletContext mockContext = new MockServletContext() {
      @Override
      public InputStream getResourceAsStream(String resource) {
        requestedResource.append(resource);
        return null;
      }
    };
    RemoteServiceServlet rss = new RemoteServiceServlet();
    rss.init(new MockServletConfig(mockContext));
    MockHttpServletRequestContextPath mockRequest = new MockHttpServletRequestContextPath();
    mockRequest.contextPath = "/MyModule";

    SerializationPolicy policy = rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/MyModule/", "../../secret");
    assertNull(policy);
    assertEquals("no resource may be requested for an invalid strong name",
        "", requestedResource.toString());
  }

  public void testDoGetSerializationPolicy_ContextPathBoundary()
      throws ServletException {
    final StringBuilder requestedResource = new StringBuilder();
    MockServletContext mockContext = new MockServletContext() {
      @Override
      public InputStream getResourceAsStream(String resource) {
        requestedResource.append(resource);
        return null;
      }
    };
    RemoteServiceServlet rss = new RemoteServiceServlet();
    rss.init(new MockServletConfig(mockContext));
    MockHttpServletRequestContextPath mockRequest = new MockHttpServletRequestContextPath();
    mockRequest.contextPath = "/app";

    // A sibling context that merely shares the /app prefix is not this web app.
    assertNull(rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/app-evil/", "12345"));
    assertEquals("", requestedResource.toString());

    // A module below the context path still resolves, context-relative.
    assertNull(rss.doGetSerializationPolicy(
        mockRequest, "http://www.google.com/app/module/", "12345"));
    assertEquals("/module/12345.gwt.rpc", requestedResource.toString());
  }

  private static class CountingRemoteServiceServlet extends RemoteServiceServlet {
    int loadCount;
    SerializationPolicy policyToReturn;

    @Override
    protected SerializationPolicy doGetSerializationPolicy(HttpServletRequest request,
        String moduleBaseURL, String strongName) {
      loadCount++;
      return policyToReturn;
    }
  }

  public void testGetSerializationPolicy_InvalidStrongNameNotLoadedOrCached()
      throws ServletException {
    CountingRemoteServiceServlet rss = new CountingRemoteServiceServlet();
    rss.init(new MockServletConfig(new MockServletContext()));
    rss.policyToReturn = RPC.getDefaultSerializationPolicy();
    assertNotNull(rss.getSerializationPolicy("http://host/app/", "../../secret"));
    assertEquals(0, rss.loadCount);
  }

  public void testGetSerializationPolicy_FallbackIsCached()
      throws ServletException {
    CountingRemoteServiceServlet rss = new CountingRemoteServiceServlet();
    rss.init(new MockServletConfig(new MockServletContext()));
    rss.policyToReturn = null;
    assertNotNull(rss.getSerializationPolicy("http://host/app/", "invented1"));
    assertNotNull(rss.getSerializationPolicy("http://host/app/", "invented1"));
    assertEquals("the legacy fallback is cached, as before", 1, rss.loadCount);
  }

  public void testGetSerializationPolicy_CacheIsBounded() throws ServletException {
    CountingRemoteServiceServlet rss = new CountingRemoteServiceServlet();
    rss.init(new MockServletConfig(new MockServletContext()));
    rss.policyToReturn = RPC.getDefaultSerializationPolicy();
    for (int i = 0; i < 200; i++) {
      rss.getSerializationPolicy("http://host/app/", "strong" + i);
    }
    assertEquals(200, rss.loadCount);
    // The most recent entry is still cached.
    rss.getSerializationPolicy("http://host/app/", "strong199");
    assertEquals(200, rss.loadCount);
    // The earliest entry was evicted when the bound was reached.
    rss.getSerializationPolicy("http://host/app/", "strong0");
    assertEquals(201, rss.loadCount);
  }

  public void testGetSerializationPolicy_CacheEvictsLeastRecentlyUsed()
      throws ServletException {
    CountingRemoteServiceServlet rss = new CountingRemoteServiceServlet();
    rss.init(new MockServletConfig(new MockServletContext()));
    rss.policyToReturn = RPC.getDefaultSerializationPolicy();
    for (int i = 0; i < 128; i++) {
      rss.getSerializationPolicy("http://host/app/", "strong" + i);
    }
    assertEquals(128, rss.loadCount);
    // Touch the eldest entry so it is no longer least recently used.
    rss.getSerializationPolicy("http://host/app/", "strong0");
    assertEquals(128, rss.loadCount);
    // One new entry evicts strong1, not the recently used strong0.
    rss.getSerializationPolicy("http://host/app/", "strong128");
    assertEquals(129, rss.loadCount);
    rss.getSerializationPolicy("http://host/app/", "strong0");
    assertEquals("recently used entry must survive eviction", 129, rss.loadCount);
    rss.getSerializationPolicy("http://host/app/", "strong1");
    assertEquals("least recently used entry must be evicted", 130, rss.loadCount);
  }

  public void testGetCodeServerPolicyUrl_InvalidStrongName()
      throws ServletException {
    System.setProperty("gwt.codeserver.port", "9999");
    try {
      RemoteServiceServlet rss = new RemoteServiceServlet();
      rss.init(new MockServletConfig(new MockServletContext()));
      assertNull(rss.getCodeServerPolicyUrl("../../secret"));
      assertNull(rss.getCodeServerPolicyUrl(null));
      assertEquals("http://localhost:9999/policies/abc123.gwt.rpc",
          rss.getCodeServerPolicyUrl("abc123"));
    } finally {
      System.clearProperty("gwt.codeserver.port");
    }
  }

  private void assertDeserializeFields(SerializationPolicy policy,
      Class<?> clazz) {
    assertTrue(policy.shouldDeserializeFields(clazz));
  }

  private void assertNotDeserializeFields(SerializationPolicy policy,
      Class<?> clazz) {
    assertFalse(policy.shouldDeserializeFields(clazz));
  }

  private void assertNotValidDeserialize(SerializationPolicy policy,
      Class<?> clazz) {
    try {
      policy.validateDeserialize(clazz);
      fail("assertNotValidDeserialize: " + clazz.getName()
          + " failed to throw an exception");
    } catch (SerializationException e) {
      // expected
    }
  }

  private void assertValidDeserialize(SerializationPolicy policy, Class<?> clazz)
      throws SerializationException {
    policy.validateDeserialize(clazz);
  }
}

/*
 * Copyright 2026 Google Inc.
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
package com.google.gwt.dev.codeserver;

import junit.framework.TestCase;

/**
 * Tests for the same-origin guard on {@code /clean} in {@link WebServer}.
 */
public class WebServerTest extends TestCase {

  private static final String HOST = "127.0.0.1:9876";
  private static final String LOCALHOST_HOST = "localhost:9876";

  public void testSameOriginOriginAllowed() {
    // The front page's XHR to /clean sends an Origin for the code server itself.
    checkAllowed(HOST, "http://127.0.0.1:9876", null);
    checkAllowed(HOST, "http://127.0.0.1:9876", "http://127.0.0.1:9876/");
    checkAllowed(LOCALHOST_HOST, "http://localhost:9876", "http://localhost:9876/");
  }

  public void testSameOriginRefererAllowed() {
    // Direct navigation to /clean from the front page sends only a Referer.
    checkAllowed(HOST, null, "http://127.0.0.1:9876/");
    checkAllowed(HOST, null, "http://127.0.0.1:9876/clean/com.example.App");
  }

  public void testForeignOriginRejected() {
    checkRejected(HOST, "https://evil.example", null);
    checkRejected(HOST, "http://evil.example:9876", null);
    checkRejected(HOST, "http://127.0.0.1.evil.example:9876", null);
  }

  public void testForeignRefererRejected() {
    // The <img> attack: a cross-origin subresource request sends only a Referer.
    checkRejected(HOST, null, "https://evil.example/");
    checkRejected(HOST, null, "http://evil.example:9876/clean/com.example.App");
    checkRejected(HOST, null, "http://evil.example/");
  }

  public void testEitherMismatchedHeaderRejected() {
    // One matching header does not rescue the other one.
    checkRejected(HOST, "http://127.0.0.1:9876", "https://evil.example/");
    checkRejected(HOST, "https://evil.example", "http://127.0.0.1:9876/");
  }

  public void testMissingHeadersAllowed() {
    // Direct navigation sends neither header, so both may be absent.
    checkAllowed(HOST, null, null);
    checkAllowed(null, null, null);
    checkAllowed(HOST, "", "");
    checkAllowed(HOST, "http://127.0.0.1:9876", null);
    checkAllowed(HOST, null, "http://127.0.0.1:9876/");
  }

  public void testMalformedHeaderRejected() {
    checkRejected(HOST, "not a url", null);
    checkRejected(HOST, "http://", null);
    // An opaque origin (e.g. from a sandboxed iframe) has no host.
    checkRejected(HOST, "null", null);
    // An Origin without a scheme has no host either.
    checkRejected(HOST, "127.0.0.1:9876", null);
    checkRejected(HOST, null, "not a url");
    checkRejected(HOST, null, "http://[::1");
    // A Host header that cannot be parsed cannot be verified.
    checkRejected("[::1", "http://[::1]:9876", null);
  }

  public void testSameHostDifferentPortRejected() {
    // Another server on localhost is not the code server.
    checkRejected(HOST, "http://127.0.0.1:3000", null);
    checkRejected(HOST, null, "http://127.0.0.1:3000/");
    // An Origin without an explicit port means the default port (80 here), not 9876.
    checkRejected(HOST, "http://127.0.0.1", null);
  }

  public void testHostComparisonIgnoresCaseAndTrailingDot() {
    checkAllowed(LOCALHOST_HOST, "HTTP://LOCALHOST:9876", null);
    checkAllowed("LOCALHOST:9876", "http://localhost:9876", null);
    checkAllowed(HOST, "http://127.0.0.1.:9876", null);
  }

  public void testIpv6SameOriginAllowed() {
    checkAllowed("[::1]:9876", "http://[::1]:9876", "http://[::1]:9876/");
    checkRejected("[::1]:9876", "http://[::2]:9876", null);
  }

  public void testMissingHostWithHeaderPresentRejected() {
    checkRejected(null, "http://127.0.0.1:9876", null);
    checkRejected("", null, "http://127.0.0.1:9876/");
  }

  private void checkAllowed(String host, String origin, String referer) {
    assertTrue("should be allowed: host=" + host + ", origin=" + origin + ", referer=" + referer,
        WebServer.isSameOriginRequest(host, origin, referer));
  }

  private void checkRejected(String host, String origin, String referer) {
    assertFalse("should be rejected: host=" + host + ", origin=" + origin + ", referer=" + referer,
        WebServer.isSameOriginRequest(host, origin, referer));
  }
}

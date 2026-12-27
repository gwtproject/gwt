/*
 * Copyright 2011 Google Inc.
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
package com.google.web.bindery.autobean.vm;

import com.google.web.bindery.autobean.shared.Splittable;
import com.google.web.bindery.autobean.shared.SplittableTest;
import com.google.web.bindery.autobean.shared.impl.StringQuoter;

/**
 * A JRE-only version of SplittableTest.
 */
public class SplittableJreTest extends SplittableTest {
  @Override
  public String getModuleName() {
    return null;
  }

  private static String nestedArray(int depth) {
    StringBuilder payload = new StringBuilder();
    for (int i = 0; i < depth; i++) {
      payload.append('[');
    }
    for (int i = 0; i < depth; i++) {
      payload.append(']');
    }
    return payload.toString();
  }

  public void testModeratelyNestedPayload() {
    Splittable data = StringQuoter.split(nestedArray(100));
    int depth = 0;
    while (data != null && data.isIndexed() && data.size() > 0) {
      depth++;
      data = data.get(0);
    }
    assertEquals(99, depth);
  }

  /**
   * A payload nested far deeper than any real request must be rejected
   * with an exception, not overflow the stack in the JSON parser.
   */
  public void testDeeplyNestedPayload() {
    try {
      StringQuoter.split(nestedArray(600));
      fail("Should have thrown a RuntimeException");
    } catch (RuntimeException e) {
      assertTrue(e.getMessage().contains("nesting too deep"));
    }
  }

  public void testBracketsInsideStringsDoNotCount() {
    StringBuilder payload = new StringBuilder("[\"");
    for (int i = 0; i < 600; i++) {
      payload.append('[');
    }
    payload.append("\\\""); // escaped quote, still inside the string
    for (int i = 0; i < 600; i++) {
      payload.append(']');
    }
    payload.append("\"]");
    Splittable data = StringQuoter.split(payload.toString());
    assertEquals(1201, data.get(0).asString().length());
  }
}

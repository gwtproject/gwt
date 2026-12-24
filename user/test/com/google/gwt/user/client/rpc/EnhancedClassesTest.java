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
package com.google.gwt.user.client.rpc;

import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.impl.WeakMapping;
import com.google.gwt.user.client.rpc.EnhancedClassesTestService.Entity;

/**
 * Tests that a client can receive enhanced classes and send them back if the service signs the
 * fields that the client does not know about.
 */
public class EnhancedClassesTest extends RpcTestBase {

  /**
   * The key that generated field serializers use for a direct subclass of Object.
   */
  private static final String OPAQUE_DATA_KEY = "server-enhanced-data-1";

  private abstract static class TestCallback<T> implements AsyncCallback<T> {
    @Override
    public void onFailure(Throwable caught) {
      TestSetValidator.rethrowException(caught);
    }
  }

  public void testRoundTrip() {
    final EnhancedClassesTestServiceAsync service = getServiceAsync();
    delayTestFinishForRpc();
    service.load(new TestCallback<Entity>() {
      @Override
      public void onSuccess(Entity entity) {
        assertEquals("name", entity.name);
        entity.name = "new name";
        service.describe(entity, new TestCallback<String>() {
          @Override
          public void onSuccess(String result) {
            assertEquals("new name,server-only value", result);
            finishTest();
          }
        });
      }
    });
  }

  public void testCreatedOnClient() {
    delayTestFinishForRpc();
    Entity entity = new Entity();
    entity.name = "client";
    getServiceAsync().describe(entity, new TestCallback<String>() {
      @Override
      public void onSuccess(String result) {
        assertEquals("client,null", result);
        finishTest();
      }
    });
  }

  public void testModifiedDataIsRejected() {
    final EnhancedClassesTestServiceAsync service = getServiceAsync();
    delayTestFinishForRpc();
    service.load(new TestCallback<Entity>() {
      @Override
      public void onSuccess(Entity entity) {
        String opaqueData = (String) WeakMapping.get(entity, OPAQUE_DATA_KEY);
        assertNotNull(opaqueData);
        WeakMapping.set(entity, OPAQUE_DATA_KEY, opaqueData + "AAAA");
        service.describe(entity, new AsyncCallback<String>() {
          @Override
          public void onFailure(Throwable caught) {
            assertTrue(caught instanceof IncompatibleRemoteServiceException);
            finishTest();
          }

          @Override
          public void onSuccess(String result) {
            fail("The server accepted modified data");
          }
        });
      }
    });
  }

  private static EnhancedClassesTestServiceAsync getServiceAsync() {
    EnhancedClassesTestServiceAsync service = GWT.create(EnhancedClassesTestService.class);
    ((ServiceDefTarget) service).setServiceEntryPoint(GWT.getModuleBaseURL() + "enhancedclasses");
    return service;
  }
}

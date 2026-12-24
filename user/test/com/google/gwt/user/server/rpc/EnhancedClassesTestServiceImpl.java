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

import com.google.gwt.user.client.rpc.EnhancedClassesTestService;

/**
 * Server implementation of the {@link EnhancedClassesTestService} interface, which signs the
 * server-only data.
 */
public class EnhancedClassesTestServiceImpl extends RemoteServiceServlet
    implements EnhancedClassesTestService {

  private static final EnhancedClassSignatureHandler HANDLER =
      new HmacEnhancedClassSignatureHandler();

  @Override
  public Entity load() {
    Entity entity = new Entity();
    entity.name = "name";
    entity.serverOnly = "server-only value";
    return entity;
  }

  @Override
  public String describe(Entity entity) {
    return entity.name + "," + entity.serverOnly;
  }

  @Override
  protected EnhancedClassSignatureHandler getEnhancedClassSignatureHandler() {
    return HANDLER;
  }
}

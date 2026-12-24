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

import com.google.gwt.core.shared.GwtIncompatible;

import java.io.Serializable;

/**
 * Service interface for {@link EnhancedClassesTest}.
 */
public interface EnhancedClassesTestService extends RemoteService {

  /**
   * An enhanced class, see the {@code rpc.enhancedClasses} property in RPCSuite.gwt.xml.
   */
  class Entity implements Serializable {
    public String name;

    /**
     * Not known to the client, like a field that is added by a JPA or JDO implementation.
     */
    @GwtIncompatible
    public String serverOnly;
  }

  /**
   * Returns an entity with server-only data.
   */
  Entity load();

  /**
   * Returns the fields of the entity as the server sees them, separated by a comma.
   */
  String describe(Entity entity);
}

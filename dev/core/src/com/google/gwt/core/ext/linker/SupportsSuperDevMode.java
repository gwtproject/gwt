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
package com.google.gwt.core.ext.linker;

/**
 * Marks a primary linker as compatible with Super Dev Mode.
 *
 * <p>The code server trusts this declaration. The linker must support loading the compiled
 * application from the code server and respect the {@code devModeRedirectEnabled} setting
 * to avoid redirecting back to the code server.
 *
 * <p>The module must retain the configuration properties supplied by GWT Core. The code server
 * overrides {@code devModeRedirectEnabled}, {@code computeScriptBaseJs} and
 * {@code includeSourceMapUrl}. When {@code installCode} is enabled, it disables it and resets
 * {@code installScriptJs}. It also resets {@code includeBootstrapInPrimaryFragment},
 * {@code permutationsJs} and {@code propertiesJs} when present.
 *
 * <p>Legacy {@link com.google.gwt.core.linker.IFrameLinker} subclasses are always replaced by
 * {@link com.google.gwt.core.linker.CrossSiteIframeLinker} before this marker is checked.
 */
public interface SupportsSuperDevMode {
}

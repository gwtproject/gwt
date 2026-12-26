/*
 * Copyright 2009 Google Inc.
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
package com.google.gwt.uibinder.rebind;

import com.google.gwt.core.ext.TreeLogger;
import com.google.gwt.dev.resource.Resource;
import com.google.gwt.dev.resource.ResourceOracle;
import com.google.gwt.dev.util.collect.Sets;

import com.google.gwt.thirdparty.guava.common.io.ByteStreams;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Makes the sax xml parser use the {@link ResourceOracle}.
 * <p>
 * Does special case handling of GWT specific DTDs to be fetched from our
 * download site. If the requested uri starts with
 * <code>http://dl.google.com/gwt/DTD/</code> (or one or two others), provides
 * the contents from a built in resource rather than allowing sax to make a
 * network request.
 * <p>
 * Unknown external entities fail closed: only the known DTD prefixes above
 * and classpath-relative resources are resolved. Anything else (for example
 * {@code file:} or {@code http:} urls, absolute paths, or protocol-relative
 * urls) resolves to an empty source rather than being fetched by sax.
 */
class GwtResourceEntityResolver implements EntityResolver {

  private static final Set<String> EXTERNAL_PREFIXES = Collections.unmodifiableSet(Sets.create(
      new String[] {"http://www.google.com/gwt/DTD/",
          "http://google-web-toolkit.googlecode.com/files/",
          "http://dl.google.com/gwt/DTD/", "https://dl-ssl.google.com/gwt/DTD/"}));

  private static final String RESOURCES = "com/google/gwt/uibinder/resources/";

  private static final Pattern SCHEME_PATTERN =
      Pattern.compile("^[A-Za-z][A-Za-z0-9+.-]*:.*$", Pattern.DOTALL);

  private String pathBase;
  private final ResourceOracle resourceOracle;
  private final TreeLogger logger;

  public GwtResourceEntityResolver(TreeLogger logger, ResourceOracle resourceOracle,
      String pathBase) {
    this.logger = logger;
    this.resourceOracle = resourceOracle;
    this.pathBase = pathBase;
  }

  @Override
  public InputSource resolveEntity(String publicId, String systemId) {
    Resource resource = null;
    if (systemId != null) {
      String matchingPrefix = findMatchingPrefix(systemId);
      if (matchingPrefix != null) {
        resource =
            resourceOracle.getResource(RESOURCES + systemId.substring(matchingPrefix.length()));
      } else if (isClasspathRelative(systemId)) {
        resource = resourceOracle.getResource(pathBase + systemId);
      }
    }
    if (resource != null) {
      String content;
      try (InputStream is = resource.openContents()) {
        content = new String(ByteStreams.toByteArray(is), StandardCharsets.UTF_8);
      } catch (IOException ex) {
        logger.log(TreeLogger.ERROR, "Error reading resource: " + resource.getLocation());
        throw new RuntimeException(ex);
      }
      InputSource inputSource = new InputSource(new StringReader(content));
      inputSource.setPublicId(publicId);
      inputSource.setSystemId(resource.getPath());
      return inputSource;
    }

    /*
     * Fail closed: returning null would let sax open the systemId itself,
     * fetching unknown external entities over the network or from disk.
     */
    return emptyInputSource(publicId);
  }

  private static InputSource emptyInputSource(String publicId) {
    InputSource inputSource = new InputSource(new StringReader(""));
    inputSource.setPublicId(publicId);
    return inputSource;
  }

  private static boolean isClasspathRelative(String systemId) {
    String trimmed = systemId.trim();
    return !trimmed.startsWith("/") && !trimmed.startsWith("\\")
        && !SCHEME_PATTERN.matcher(trimmed).matches();
  }

  private String findMatchingPrefix(String systemId) {
    for (String prefix : EXTERNAL_PREFIXES) {
      if (systemId.startsWith(prefix)) {
        return prefix;
      }
    }
    return null;
  }
}

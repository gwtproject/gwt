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
function __MODULE_FUNC__(base) {
  var $wnd = window, $doc = document;
  var __gwt_getMetaProperty, __gwt_isKnownPropertyValue, __propertyErrorFunction;
  var active = $wnd.__gwt_activeModules = $wnd.__gwt_activeModules || {};
  active['__MODULE_NAME__'] = {moduleName: '__MODULE_NAME__', moduleBase: base};
  $wnd.__MODULE_FUNC__ = __MODULE_FUNC__;
  __MODULE_FUNC__.__moduleName = '__MODULE_NAME__';
  __MODULE_FUNC__.__moduleBase = base;
  __MODULE_FUNC__.__softPermutationId = 0;
  __MODULE_FUNC__.__sendStats = sendStats;
  __MODULE_FUNC__.__moduleStartupDone = function(permProps) {
    var bindings = active['__MODULE_NAME__'].bindings;
    active['__MODULE_NAME__'].bindings = function() {
      var props = bindings ? bindings() : {};
      var pairs = permProps[__MODULE_FUNC__.__softPermutationId];
      for (var i = 0; i < pairs.length; i++) {
        props[pairs[i][0]] = pairs[i][1];
      }
      return props;
    };
  };

  function sendStats(group, type) {
    if ($wnd.__gwtStatsEvent) {
      $wnd.__gwtStatsEvent({
        moduleName: '__MODULE_NAME__', sessionId: $wnd.__gwtStatsSessionId,
        subSystem: 'startup', evtGroup: group, millis: (new Date()).getTime(), type: type
      });
    }
  }

  function isHostedMode() {
    return false;
  }

  __PROCESS_METAS__
  __COMPUTE_URL_FOR_RESOURCE__
  __PERMUTATIONS__
  __LOAD_STYLESHEETS__

  sendStats('bootstrap', 'begin');
  processMetas();
  var file = getCompiledCodeFilename();
  __MODULE_FUNC__.__gwt_getMetaProperty = __gwt_getMetaProperty;
  __MODULE_FUNC__.__gwt_isKnownPropertyValue = __gwt_isKnownPropertyValue;
  loadExternalStylesheets();
  sendStats('bootstrap', 'end');
  return file;
}

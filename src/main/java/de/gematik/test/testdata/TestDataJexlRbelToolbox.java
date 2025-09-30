/*
 * Copyright 2025 gematik GmbH
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes by gematik find details in the "Readme" file.
 */
package de.gematik.test.testdata;

import de.gematik.rbellogger.data.RbelElement;
import de.gematik.rbellogger.data.core.RbelValueFacet;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import java.util.NoSuchElementException;

@SuppressWarnings("unused")
public class TestDataJexlRbelToolbox {

  public RbelElement kvnr(String kvnr) {
    return TestDataQuery.findElementByPath(kvnrPath(kvnr));
  }

  public RbelElement alias(String alias) {
    return TestDataQuery.findElementByPath(aliasPath(alias));
  }

  public RbelElement patient(String id) {
    return TestDataQuery.findElementByPath("$.patients." + resolve(id));
  }

  public RbelElement find(String rbelPath) {
    return TestDataQuery.findElementByPath(rbelPath);
  }

  public String kvnrPath(String kvnr) {
    return "$.patients.[?(@.persondata.kvnr == '" + resolve(kvnr) + "')]";
  }

  public String aliasPath(String alias) {
    return "$.patients.[?(@.alias.. == '" + resolve(alias) + "')]";
  }

  public String prop(RbelElement element, String rbelPathToProp) {
    String resolvedRbelPathToProp = resolve(rbelPathToProp);
    return element
        .findElement(resolvedRbelPathToProp)
        .flatMap(el -> el.getFacet(RbelValueFacet.class))
        .map(RbelValueFacet::getValue)
        .map(Object::toString)
        .orElseThrow(
            () ->
                new NoSuchElementException(
                    "Unable to find a matching element for '"
                        + rbelPathToProp
                        + "' resolved to '"
                        + resolvedRbelPathToProp
                        + "'"));
  }

  private String resolve(String rbelPath) {
    return TigerGlobalConfiguration.resolvePlaceholders(rbelPath);
  }
}

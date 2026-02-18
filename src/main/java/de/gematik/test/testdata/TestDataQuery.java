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
import de.gematik.test.testdata.exceptions.NoSuchTestDataException;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import java.util.Collection;

public class TestDataQuery {
  private TestDataQuery() {}

  /**
   * @return exactly one element for the given Rbel path.
   * @see #findElementsByPath(String)
   */
  public static RbelElement findElementByPath(String rbelPath) {
    return findChildOf(TestDataManager.getTestDataRoot(), rbelPath);
  }

  public static String resolve(String rbelPath) {
    return TigerGlobalConfiguration.resolvePlaceholders(rbelPath);
  }

  public static String getValueFor(String rbelPath) {
    return findChildOf(TestDataManager.getTestDataRoot(), rbelPath)
        .getFacetOrFail(RbelValueFacet.class)
        .getValue()
        .toString();
  }

  public static String getValueFor(RbelElement elem, String rbelPath) {
    return findChildOf(elem, rbelPath).getFacetOrFail(RbelValueFacet.class).getValue().toString();
  }

  private static RbelElement findChildOf(RbelElement elem, String rbelPath) {
    String resolvedRbelPath = TigerGlobalConfiguration.resolvePlaceholders(rbelPath);
    return elem.findElement(resolvedRbelPath)
        .orElseThrow(
            () ->
                new NoSuchTestDataException(
                    "Could not find element for path: " + resolvedRbelPath));
  }

  /**
   * @return a list of {@link RbelElement} resolving the given Rbel path.
   * @see #findElementByPath(String)
   */
  public static Collection<RbelElement> findElementsByPath(final String rbelPath) {
    final String resolvedPath = TigerGlobalConfiguration.resolvePlaceholders(rbelPath);
    return TestDataManager.getTestDataRoot().findRbelPathMembers(resolvedPath);
  }
}

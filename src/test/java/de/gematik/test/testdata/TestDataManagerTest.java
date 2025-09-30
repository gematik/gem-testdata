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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import de.gematik.test.testdata.exceptions.TestDataInitializationException;
import de.gematik.test.testdata.validation.TestDataValidator;
import java.io.File;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import uk.org.webcompere.systemstubs.jupiter.SystemStubsExtension;
import uk.org.webcompere.systemstubs.stream.SystemOut;

class TestDataManagerTest {

  @Test
  void testNotInitialized() {
    TestDataManager.reset();
    assertThatThrownBy(TestDataManager::getTestDataManager)
        .isInstanceOf(TestDataInitializationException.class)
        .hasMessageContaining("Test data manager not initialized");
  }

  @Test
  @ExtendWith(SystemStubsExtension.class)
  void testLocalFolderNotExisting(SystemOut systemOut) {
    TestDataManager.reset();
    TestDataManager.initialize(new File("NOPEDOESNOTEXIST"));

    String log = systemOut.getText();
    assertThat(log).isEmpty();
  }

  @Test
  void testLocalYamlIsInvalid() {
    TestDataManager.reset();
    assertThatThrownBy(
            () -> TestDataManager.initialize(new File("src/test/resources/invalidlocaltestdata")))
        .isInstanceOf(TestDataInitializationException.class)
        .hasMessageContaining("Could not load local test data file");
  }

  @Test
  void testDatasetIsValid() {
    assertThatNoException().isThrownBy(TestDataValidator::main);
  }
}

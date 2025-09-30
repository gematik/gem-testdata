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

import java.io.File;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test class for {@link TestDataManager}. This class tests the basic loading of test data from
 * classpath AND local folder and makes sure that nodes from the local folder overwrite nodes from
 * the classpath without emptying the neighboring nodes.
 */
class LocalOverwritesTest {
  @BeforeAll
  static void initTestDataMgrWithLocalData() {
    TestDataManager.reset();
    TestDataManager.initialize();
  }

  @Test
  void testLocalFileOverwrites_OK() {
    assertThat(
            TestDataQuery.resolve("!{td:prop(td:kvnr('X123456789'), '$.persondata.name.given')}"))
        .isEqualTo("Franz-Josef");

    TestDataManager.reset();
    TestDataManager.initialize(new File("src/test/resources/localtestdata"));

    assertThat(
            TestDataQuery.resolve("!{td:prop(td:kvnr('X123456789'), '$.persondata.name.given')}"))
        .isEqualTo("Franz-Josef-Und-Maria");
    assertThat(
            TestDataQuery.resolve("!{td:prop(td:kvnr('X123456789'), '$.persondata.name.family')}"))
        .isEqualTo("Wittgenstein");

    assertThat(TestDataQuery.resolve("!{td:prop(td:kvnr('X123456789'), '$.cards.0.file')}"))
        .contains("<root>something</root>");
  }
}

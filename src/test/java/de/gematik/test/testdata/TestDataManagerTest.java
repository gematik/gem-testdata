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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import de.gematik.test.testdata.exceptions.NoSuchTestDataException;
import de.gematik.test.testdata.exceptions.TestDataInitializationException;
import de.gematik.test.testdata.model.Patient;
import de.gematik.test.testdata.validation.TestDataValidator;
import java.io.File;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uk.org.webcompere.systemstubs.jupiter.SystemStubsExtension;
import uk.org.webcompere.systemstubs.stream.SystemOut;

class TestDataManagerTest {

  @Nested
  class Initialization {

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

  @Nested
  class RbelGetters {
    private TestDataManager testDataManager;

    @BeforeEach
    public void setup() throws URISyntaxException {
      TestDataManager.reset();
      final URL resource = getClass().getClassLoader().getResource("localtestdata/");
      final Set<Path> locations = Set.of(Path.of(resource.toURI()));
      testDataManager = TestDataManager.initializeWithClasspath(locations);
    }

    @Test
    void thatGetStringReturnsString() {
      final String actual =
          testDataManager.getString("$.patients.wittgenstein.persondata.name.given");
      assertThat(actual).isEqualTo("Franz-Josef-Und-Maria");
    }

    @Test
    void thatGetStringSupportsJexl() {
      final String actual = testDataManager.getString("$..[?(@. == 'Franz-Josef-Und-Maria')]");
      assertThat(actual).isEqualTo("Franz-Josef-Und-Maria");
    }

    @Test
    void thatGetStringRaisesExceptionWhenNotFound() {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(() -> testDataManager.getString("$.patients.unknown"));
    }

    @Test
    void thatGetIntReturnsInt() {
      final int actual =
          testDataManager.getInteger("$.patients.wittgenstein.additionaldata.integer");
      assertThat(actual).isEqualTo(1234);
    }

    @Test
    void thatGetIntSupportsJexl() {
      final int actual = testDataManager.getInteger("$..[?(@. == 1234)]");
      assertThat(actual).isEqualTo(1234);
    }

    @Test
    void thatGetIntRaisesExceptionWhenNotFound() {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(() -> testDataManager.getInteger("$.patients.unknown"));
    }

    @Test
    void thatGetIntRaisesExceptionWhenNotInt() {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(
              () -> testDataManager.getInteger("$.patients.wittgenstein.persondata.name.given"));
    }

    @Test
    void thatGetClassReturnsClass() {
      final String classes =
          testDataManager.getClass("$.patients.wittgenstein.persondata.name.given", String.class);
      assertThat(classes).isEqualTo("Franz-Josef-Und-Maria");
    }

    @Test
    void thatGetClassSupportsRbel() {
      final String classes =
          testDataManager.getClass(
              "$.patients..[?(@..given == 'Franz-Josef-Und-Maria')].given", String.class);
      assertThat(classes).isEqualTo("Franz-Josef-Und-Maria");
    }

    @Test
    void thatGetClassRaisesExceptionIfUnableToDeserialize() {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(
              () ->
                  testDataManager.getClass(
                      "$.patients.wittgenstein.persondata.name.given", Integer.class));
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(() -> testDataManager.getClass("$.patients.unknown", String.class));
    }

    @Test
    void thatGetClassesFromListReturnsList() {
      final List<String> strings =
          testDataManager.getClasses(
              "$.patients.wittgenstein.additionaldata.strings", String.class);
      assertThat(strings).containsExactlyInAnyOrder("hello", "world");

      final List<Integer> integers =
          testDataManager.getClasses(
              "$.patients.wittgenstein.additionaldata.integers", Integer.class);
      assertThat(integers).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void thatGetClassesFromListReturnsEmptyCollection() {
      final List<String> strings =
          testDataManager.getClassesFromList("$.patients..empty", String.class);
      assertThat(strings).isEmpty();
    }

    @Test
    void thatGetClassesFromListReturnsElements() {
      final List<String> strings =
          testDataManager.getClassesFromList(
              "$.patients.wittgenstein.additionaldata.string", String.class);
      assertThat(strings).containsExactly("single");
    }

    @Test
    void thatGetClassesSupportsMultipleElementsForOneSelector() {
      final List<String> strings =
          testDataManager.getClassesFromList("$.patients..kvnr", String.class);
      assertThat(strings).hasSizeGreaterThan(1);
    }

    @Test
    void thatGetClassesSupportsRbel() {
      final List<String> strings =
          testDataManager.getClasses(
              "$.patients.[?(@..name.given == 'Franz-Josef-Und-Maria')].additionaldata.strings",
              String.class);
      assertThat(strings).containsExactlyInAnyOrder("hello", "world");

      final List<Integer> integers =
          testDataManager.getClasses(
              "$.patients.[?(@..name.given == 'Franz-Josef-Und-Maria')].additionaldata.integers",
              Integer.class);
      assertThat(integers).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void thatGetClassesRaisesExceptionIfAtLeastOneClassDoesNotMatch() {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(
              () ->
                  testDataManager.getClasses(
                      "$.patients.Wittgenstein.additionalData.mix", Integer.class));
    }

    @Test
    void thatGetPatientReturnsPatient() {
      final Patient patient = testDataManager.getPatient("$.patients.wittgenstein");
      assertThat(patient).isNotNull();
      assertThat(patient.getPersonData().getKvnr()).isEqualTo("X123456789");
    }

    @Test
    void thatGetPatientSupportsRbel() {
      final Patient patient = testDataManager.getPatient("$.patients.[?(@..kvnr == 'X123456789')]");
      assertThat(patient).isNotNull();
      assertThat(patient.getPersonData().getKvnr()).isEqualTo("X123456789");
    }

    @Test
    void thatGetPatientRaisesExceptionIfDataIsNull() {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(() -> testDataManager.getPatient("$.patients.null"));
    }

    @Test
    void thatGetPatientReturnsEmptyPatientIfDataDoesNotMatch() {
      final Patient patient = testDataManager.getPatient("$.patients.wittgenstein.additionaldata");
      assertThat(patient.getPersonData()).isNull();
    }

    @Test
    void thatGetPatientsReturnsPatients() {
      final Map<String, Patient> patients = testDataManager.getPatients("testdata.patients");
      assertThat(patients).isNotEmpty();
      assertThat(patients.values())
          .extracting("personData.kvnr")
          .containsExactlyInAnyOrder(
              "X110660952", "X110685854", "X110640137", "X110606439", "X110406067", "X123456789");
    }

    @ValueSource(
        strings = {
          "this.path.does.not.exist",
          // deliberately mismatch data type
          "patients.Wittgenstein.personData.name.given",
          // we don't support empty maps, because there is no easy way to check
          // for path existenc
          "patients.nodata"
        })
    @ParameterizedTest
    void thatGetPatientsRaisesException(final String path) {
      assertThatExceptionOfType(NoSuchTestDataException.class)
          .isThrownBy(() -> testDataManager.getPatients(path));
    }
  }
}

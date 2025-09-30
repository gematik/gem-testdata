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

import de.gematik.test.testdata.model.Patient;
import de.gematik.test.testdata.model.PatientsRepository;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test class for {@link TestDataManager}. This class tests instantiating the auto generated model
 * classes from the TGC directly
 */
class PojoTest {

  @BeforeAll
  static void initTestDataMgr() {
    TestDataManager.reset();
    TestDataManager.initialize();
  }

  @Test
  void testReadToSinglePojo_OK() {
    Optional<Patient> patient =
        TigerGlobalConfiguration.instantiateConfigurationBean(
            Patient.class,
            TestDataManager.TIGER_CONFIGURATION_BASE_PATH,
            "patients",
            "Wittgenstein");
    assertThat(patient).isNotEmpty();
    assertThat(patient.get().getPersonData().getKvnr()).isEqualTo("X123456789");
  }

  @Test
  void testReadListToPojos_OK() {
    Optional<PatientsRepository> repo =
        TigerGlobalConfiguration.instantiateConfigurationBean(
            PatientsRepository.class, TestDataManager.TIGER_CONFIGURATION_BASE_PATH);
    assertThat(repo).isNotEmpty();
    assertThat(repo.get().getPatients().get("Wittgenstein").getPersonData().getKvnr())
        .isEqualTo("X123456789");
  }
}

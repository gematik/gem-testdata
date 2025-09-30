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
package de.gematik.test.testdata.glue;

import static org.assertj.core.api.Assertions.assertThat;

import de.gematik.test.testdata.PkiRepository;
import de.gematik.test.testdata.TestDataJexlPojoToolbox;
import de.gematik.test.testdata.model.Patient;
import de.gematik.test.tiger.common.pki.TigerPkiIdentity;
import io.cucumber.java.de.Dann;
import io.cucumber.java.de.Wenn;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

public class TestDataGlue {

  TestDataJexlPojoToolbox jexlPojoToolbox = new TestDataJexlPojoToolbox();

  PkiRepository pkiRepository = new PkiRepository();

  TigerPkiIdentity identity;
  Patient patient;

  @Dann("TDM lade Patient {tigerResolvedString} aus dem Testdatenarchiv")
  @When("TDM get patient {tigerResolvedString} from test data repository")
  public void tdmGetPatient(String patientName) {
    patient = jexlPojoToolbox.patient(patientName);
  }

  @Dann("TDM lade Pki für den Patient {tigerResolvedString} aus dem Testdatenarchiv")
  @When("TDM get Pki for patient {tigerResolvedString} from test data repository")
  public void tdmGetPkiForPatient(String patientName) {
    patient = jexlPojoToolbox.patient(patientName);
    identity = pkiRepository.getIdentitiesFor(patient).get(0);
  }

  @Dann(
      "TDM lade Pki {tigerResolvedString} für den Patient {tigerResolvedString} aus dem"
          + " Testdatenarchiv")
  @When(
      "TDM get Pki {tigerResolvedString} for patient {tigerResolvedString} from test data"
          + " repository")
  public void tdmGetPkiIdxForPatient(String index, String patientName) {
    patient = jexlPojoToolbox.patient(patientName);
    int i = Integer.parseInt(index);
    assertThat(i)
        .withFailMessage("Invalid index {} given for patient {} ", index, patientName)
        .isPositive()
        .isLessThanOrEqualTo(patient.getCards().size());
    identity = pkiRepository.getIdentitiesFor(patient).get(i);
  }

  @Then("TDM patient has KVNR {tigerResolvedString}")
  @Wenn("TDM Patient hat die KVNR {tigerResolvedString}")
  public void tdmPatientHasKvnr(String kvnr) {
    assertThat(patient.getPersonData().getKvnr()).isEqualTo(kvnr);
  }
}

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

import de.gematik.test.testdata.exceptions.NoSuchTestDataException;
import de.gematik.test.testdata.exceptions.TestDataInitializationException;
import de.gematik.test.testdata.model.InsurancesRepository;
import de.gematik.test.testdata.model.Patient;
import de.gematik.test.testdata.model.PatientsRepository;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import de.gematik.test.tiger.common.pki.TigerPkiIdentity;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

@SuppressWarnings("unused")
@Slf4j
public class TestDataJexlPojoToolbox {

  PkiRepository pkiRepository = new PkiRepository();

  public Patient patient(String id) {
    return TigerGlobalConfiguration.instantiateConfigurationBean(
            Patient.class, TestDataManager.TIGER_CONFIGURATION_BASE_PATH, "patients", resolve(id))
        .orElseThrow(
            () -> new NoSuchTestDataException("Unable to find any patient with id " + resolve(id)));
  }

  public Patient alias(String alias) {
    String resolvedAlias = resolve(alias);
    PatientsRepository patients = getPatientsRepository();
    return find(
            patients.getPatients().values().stream(),
            patient -> patient.getAlias().contains(resolvedAlias))
        .orElseThrow(
            () ->
                new NoSuchTestDataException(
                    "Unable to find any patient with alias " + resolvedAlias));
  }

  public Patient kvnr(String kvnr) {
    String resolvedKvnr = resolve(kvnr);
    PatientsRepository patients = getPatientsRepository();
    return find(
            patients.getPatients().values().stream(),
            patient -> patient.getPersonData().getKvnr().equals(resolvedKvnr))
        .orElseThrow(
            () ->
                new NoSuchTestDataException(
                    "Unable to find any patient with kvnr " + resolvedKvnr));
  }

  public TigerPkiIdentity pkiByIccsn(String iccsn) {
    return pkiRepository.getIdentityByIccsn(iccsn);
  }

  public TigerPkiIdentity pkiByIccsn(String iccsn, String pkiType, String variant) {
    return pkiRepository.getIdentityByIccsn(iccsn, PkiRepository.PkiType.valueOf(pkiType), variant);
  }

  public TigerPkiIdentity pkiByTelematikId(String telematikId) {
    return pkiRepository.getIdentitiesViaTelematikId(telematikId);
  }

  public TigerPkiIdentity pkiByTelematikId(String telematikId, String pkiType, String variant) {
    return pkiRepository.getIdentitiesViaTelematikId(
        telematikId, PkiRepository.PkiType.valueOf(pkiType), variant);
  }

  private Optional<Patient> find(Stream<Patient> patients, Predicate<Patient> filterFunc) {
    return patients.filter(filterFunc).findAny();
  }

  public static PatientsRepository getPatientsRepository() {
    return TigerGlobalConfiguration.instantiateConfigurationBean(
            PatientsRepository.class, TestDataManager.TIGER_CONFIGURATION_BASE_PATH)
        .orElseThrow(
            () -> new TestDataInitializationException("Unable to initialize patient repository!"));
  }

  public static InsurancesRepository getInsurancesRepository() {
    return TigerGlobalConfiguration.instantiateConfigurationBean(
            InsurancesRepository.class, TestDataManager.TIGER_CONFIGURATION_BASE_PATH)
        .orElseThrow(
            () ->
                new TestDataInitializationException("Unable to initialize insurances repository!"));
  }

  private String resolve(String rbelPath) {
    return TigerGlobalConfiguration.resolvePlaceholders(rbelPath);
  }
}

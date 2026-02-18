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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.gematik.rbellogger.data.RbelElement;
import de.gematik.test.testdata.exceptions.NoSuchTestDataException;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import de.gematik.test.tiger.common.exceptions.TigerJexlException;
import java.util.Collection;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Test class for {@link TestDataQuery}. This class tests the basic loading of test data (from
 * classpath only) and performs jexl queries from {@link TestDataJexlRbelToolbox} with placeholders
 * and the lookup methods of the TestDataQuery class.
 */
class TestDataQueryTest {

  @BeforeAll
  static void initTestDataMgr() {
    TestDataManager.reset();
    TestDataManager.initialize();
  }

  @Test
  void testJexlKvnrProp_OK() {
    var sectIdp =
        TestDataQuery.resolve("!{td:prop(td:kvnr('X123456789'), '$.services.idp.sectidp')}");
    assertThat(sectIdp).isEqualTo("Rise");
  }

  @Test
  void testGetValueFor_OK() {
    var sectIdp = TestDataQuery.getValueFor("$.patients.wittgenstein.services.idp.sectidp");
    assertThat(sectIdp).isEqualTo("Rise");
  }

  @Test
  void testReferencedPatient_OK() {
    TigerGlobalConfiguration.putValue("epaPatient", "$.patients.wittgenstein");
    assertThat(
            TestDataQuery.resolve("!{td:prop(td:find('${epaPatient}'),'$.services.idp.sectidp')}"))
        .isEqualTo("Rise");
    assertThat(TestDataQuery.getValueFor("${epaPatient}.services.idp.sectidp")).isEqualTo("Rise");
    assertThat(TestDataQuery.getValueFor("${epaPatient}.persondata.kvnr")).isEqualTo("X123456789");
  }

  @Test
  void testFindKvnrPath_OK() {
    var patient = TestDataQuery.findElementByPath("!{td:kvnrPath('X123456789')}");
    var kvnr = TestDataQuery.getValueFor(patient, "$.persondata.kvnr");
    assertThat(kvnr).isEqualTo("X123456789");
  }

  @Test
  void testFindAliasPath_OK() {
    var patient = TestDataQuery.findElementByPath("!{td:aliasPath('eRgId002')}");
    var kvnr = TestDataQuery.getValueFor(patient, "$.persondata.kvnr");
    assertThat(kvnr).isEqualTo("X123456789");
  }

  @Test
  void testLoadsRelatedXMLFile() {
    var patient = TestDataQuery.findElementByPath("!{td:kvnrPath('X110660952')}");
    var file = TestDataQuery.getValueFor(patient, "$.cards.0.file");
    assertThat(file).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
  }

  @Test
  void testJexlKvnrPath_NotFound() {
    assertThatThrownBy(() -> TestDataQuery.findElementByPath("!{td:kvnrPath('NOPENOTHERE')}"))
        .isInstanceOf(NoSuchTestDataException.class);
  }

  @Test
  void testFindAliasPath_NotFound() {
    assertThatThrownBy(() -> TestDataQuery.findElementByPath("!{td:aliasPath('NOPENOALIAS')}"))
        .isInstanceOf(NoSuchTestDataException.class);
  }

  @Test
  void findViaPojoAliasInTGC() {
    assertThat(
            TigerGlobalConfiguration.resolvePlaceholders(
                "!{pojo:alias('Tiger001').personData.name.family}"))
        .isEqualTo("Wittgenstein");
    assertThat(
            TigerGlobalConfiguration.resolvePlaceholders(
                "!{pojo:alias('eRgId002').personData.name.family}"))
        .isEqualTo("Wittgenstein");
  }

  @Test
  void findViaPojoKvnrInTGC() {
    assertThat(
            TigerGlobalConfiguration.resolvePlaceholders(
                "!{pojo:kvnr('X123456789').personData.name.given}"))
        .isEqualTo("Franz-Josef");
  }

  @Test
  void cardCerts() {
    assertThat(
            TigerGlobalConfiguration.resolvePlaceholders(
                "!{pojo:pkiByIccsn('80276883110000113311').certificate.issuerX500Principal.name}"))
        .contains("O=gematik GmbH NOT-VALID");
  }

  @Test
  void cardCertsExpired() {
    assertThat(
            TigerGlobalConfiguration.resolvePlaceholders(
                "!{pojo:pkiByIccsn('80276883110000168579', 'C_CH_AUT_E256',"
                    + " 'expired').certificate.issuerX500Principal.name}"))
        .contains("O=gematik GmbH NOT-VALID");
  }

  @Test
  void cardCertsRSA() {
    assertThat(
            TigerGlobalConfiguration.resolvePlaceholders(
                "!{pojo:pkiByIccsn('80276883110000168579', 'C_CH_AUT_R2048','')"
                    + ".certificate.issuerX500Principal.name}"))
        .contains("O=gematik GmbH NOT-VALID");
  }

  @Test
  void cardCerts_NotFound() {
    assertThatThrownBy(
            () ->
                TigerGlobalConfiguration.resolvePlaceholders(
                    "!{pojo:pkiByIccsn('NopeNoCert').certificate.issuerX500Principal.name}"))
        .isInstanceOf(TigerJexlException.class)
        .hasRootCauseInstanceOf(NoSuchTestDataException.class);
  }

  @Test
  void cardCerts_TypeNotFound() {
    assertThatThrownBy(
            () ->
                TigerGlobalConfiguration.resolvePlaceholders(
                    "!{pojo:pkiByIccsn('80276883110000168579', 'C_CH_AUT_R6666', '')"
                        + ".certificate.issuerX500Principal.name}"))
        .isInstanceOf(TigerJexlException.class)
        .hasRootCauseInstanceOf(IllegalArgumentException.class)
        .hasRootCauseMessage(
            "No enum constant de.gematik.test.testdata.PkiRepository.PkiType.C_CH_AUT_R6666");
  }

  @Test
  void testFindViaPojoAlias_NotFound() {
    assertThatThrownBy(
            () ->
                TigerGlobalConfiguration.resolvePlaceholders(
                    "!{pojo:alias('NOPENOALIAS').personData.name.family}"))
        .isInstanceOf(TigerJexlException.class)
        .hasRootCauseInstanceOf(NoSuchTestDataException.class);
  }

  @Test
  void testFindViaPojoKvnr_NotFound() {
    assertThatThrownBy(
            () ->
                TigerGlobalConfiguration.resolvePlaceholders(
                    "!{pojo:kvnr('NOPENOKVNR').personData.name.family}"))
        .isInstanceOf(TigerJexlException.class)
        .hasRootCauseInstanceOf(NoSuchTestDataException.class);
  }

  @Test
  void thatMultipleElementsCanBeReturned() {
    final Collection<RbelElement> elements = TestDataQuery.findElementsByPath("$..kvnr");
    assertThat(elements).hasSizeGreaterThan(1);
  }
}

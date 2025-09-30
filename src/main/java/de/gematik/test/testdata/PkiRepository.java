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
import de.gematik.test.testdata.model.Hcp;
import de.gematik.test.testdata.model.Hcpi;
import de.gematik.test.testdata.model.Patient;
import de.gematik.test.tiger.common.pki.TigerPkiIdentity;
import de.gematik.test.tiger.common.pki.TigerPkiIdentityLoader;
import java.io.File;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

/**
 * Repository for managing and retrieving PKI identities for test data. Provides access to PKI
 * identity information based on ICCSN or Telematik ID. Supports fetching identity data for
 * patients, healthcare providers (HCP), and healthcare provider institutions (HCPI). Locate PKI
 * files from both classpath resources and file system, with dynamic resource loading. Contains card
 * type definitions for use with different authentication scenarios and variants for special edge
 * cases (like expired).
 */
@SuppressWarnings("unused")
@Slf4j
public class PkiRepository {

  public enum PkiType {
    C_CH_AUT_E256,
    C_CH_AUT_R2048,
    C_SMCB_AUT_R2048_X509,
    C_SMCB_ENC_R2048_X509,
    C_SMCB_HCI_AUT_E256,
    C_SMCB_HCI_ENC_E256,
    C_SMCB_HCI_OSIG_E256,
    C_SMCB_OSIG_R2048_X509,
    C_HP_AUT_E256,
    C_HP_AUT_R2048,
    C_HP_ENC_E256,
    C_HP_ENC_R2048,
    C_HP_QES_E256,
    C_HP_QES_R2048,
  }

  public TigerPkiIdentity getIdentityByIccsn(String iccsn) {
    return getIdentity("de/gematik/test/testdata/pki", iccsn);
  }

  public TigerPkiIdentity getIdentityByIccsn(String iccsn, PkiType pkiType, String variant) {
    return getIdentity("de/gematik/test/testdata/pki", iccsn, pkiType, variant);
  }

  public TigerPkiIdentity getIdentitiesViaTelematikId(String telematikId) {
    return getIdentity("de/gematik/test/testdata/pki", telematikId);
  }

  public TigerPkiIdentity getIdentitiesViaTelematikId(
      String telematikId, PkiType pkiType, String variant) {
    return getIdentity("de/gematik/test/testdata/pki", telematikId, pkiType, variant);
  }

  public List<TigerPkiIdentity> getIdentitiesFor(Patient patient) {
    return patient.getCards().stream().map(card -> getIdentityByIccsn(card.getIccsn())).toList();
  }

  public List<TigerPkiIdentity> getIdentitiesFor(Hcp hcp) {
    return hcp.getCards().stream().map(card -> getIdentityByIccsn(card.getIccsn())).toList();
  }

  public List<TigerPkiIdentity> getIdentitiesFor(Hcpi hcpi) {
    return hcpi.getCards().stream().map(card -> getIdentityByIccsn(card.getIccsn())).toList();
  }

  private TigerPkiIdentity getIdentity(String resourcePackage, String iccsn) {
    return getIdentity(resourcePackage, iccsn, PkiType.C_CH_AUT_E256, "");
  }

  @SuppressWarnings("SameParameterValue")
  @SneakyThrows
  private TigerPkiIdentity getIdentity(
      String resourcePackage, String iccsn, PkiType type, String variant) {

    ClassLoader loader = PkiRepository.class.getClassLoader();
    Enumeration<URL> urienum = loader.getResources(resourcePackage);
    List<byte[]> byteData = new ArrayList<>();
    TigerPkiIdentity identity = null;
    final String filepattern;
    if (variant.isBlank()) {
      filepattern = iccsn + "-" + type;
    } else {
      filepattern = iccsn + "-" + type + "-" + variant;
    }
    while (urienum.hasMoreElements() && identity == null) {
      URL url = urienum.nextElement();
      if (url.getProtocol().equals("jar")) {
        Map<String, String> env = Map.of("create", "true");
        try (FileSystem fileSystem = FileSystems.newFileSystem(url.toURI(), env);
            Stream<Path> walk = Files.walk(fileSystem.getPath(resourcePackage))) {
          identity =
              walk.filter(path -> path.toString().contains(filepattern))
                  .findFirst()
                  .map(path -> TigerPkiIdentityLoader.loadRbelPkiIdentity("classpath:" + path))
                  .orElse(null);
        }
      } else {
        File[] files = new File(url.toURI()).listFiles();
        if (files != null) {
          identity =
              Arrays.stream(files)
                  .filter(file -> file.getName().contains(filepattern))
                  .findFirst()
                  .map(TigerPkiIdentityLoader::loadRbelPkiIdentityWithGuessedPassword)
                  .orElse(null);
        }
      }
    }
    if (identity == null) {
      throw new NoSuchTestDataException("No pki files for iccsn " + iccsn + " found");
    }
    return identity;
  }
}

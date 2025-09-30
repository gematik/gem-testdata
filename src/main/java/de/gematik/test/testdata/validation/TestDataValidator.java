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
package de.gematik.test.testdata.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fge.jsonschema.core.report.LogLevel;
import com.github.fge.jsonschema.core.report.ProcessingReport;
import com.github.fge.jsonschema.main.JsonSchema;
import com.github.fge.jsonschema.main.JsonSchemaFactory;
import de.gematik.test.testdata.PkiRepository;
import de.gematik.test.testdata.TestDataJexlPojoToolbox;
import de.gematik.test.testdata.TestDataManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

@Slf4j
public class TestDataValidator {

  public static void main(String... args) {
    TestDataManager.initialize();
    log.info("Validating patients...");
    validateSchemes(
        Path.of("src/main/resources/de/gematik/test/testdata/schemes/gematik-test-patients.json"),
        Path.of("src/main/resources/de/gematik/test/testdata/patient"));
    log.info("Validating health care providers...");
    validateSchemes(
        Path.of("src/main/resources/de/gematik/test/testdata/schemes/gematik-test-hcps.json"),
        Path.of("src/main/resources/de/gematik/test/testdata/hcp"));
    log.info("Validating health care provider institutions...");
    validateSchemes(
        Path.of("src/main/resources/de/gematik/test/testdata/schemes/gematik-test-hcpis.json"),
        Path.of("src/main/resources/de/gematik/test/testdata/institution"));
    log.info("Validating insurances...");
    validateSchemes(
        Path.of("src/main/resources/de/gematik/test/testdata/schemes/gematik-test-insurances.json"),
        Path.of("src/main/resources/de/gematik/test/testdata/insurance"));

    validateData();
  }

  @SneakyThrows
  private static void validateSchemes(Path jsonScheme, Path yamlFolder) {

    // Parse YAML document using SnakeYAML
    Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
    ObjectMapper objectMapper = new ObjectMapper();

    String schemaString = new String(Files.readAllBytes(jsonScheme));
    JsonNode schemaNode = objectMapper.readTree(schemaString);

    // Validate JSON against JSON Schema
    JsonSchemaFactory schemaFactory = JsonSchemaFactory.byDefault();
    JsonSchema schema = schemaFactory.getJsonSchema(schemaNode);

    List<Path> patients =
        Arrays.stream(yamlFolder.toFile().listFiles())
            .filter(file -> file.getName().toLowerCase().endsWith("yaml"))
            .map(file -> Path.of(file.toURI()))
            .toList();

    patients.forEach(
        yamlFile -> {
          String yamlString; // Using NIO to read file
          try {
            yamlString = new String(Files.readAllBytes(yamlFile));
          } catch (IOException e) {
            throw new ValidationException("Unable to read from yaml file '" + yamlFile + "'", e);
          }
          Object yamlObject = yaml.load(yamlString);

          // Convert YAML object to JSON
          JsonNode jsonNode = objectMapper.convertValue(yamlObject, JsonNode.class);

          // Load JSON Schema from file
          ProcessingReport report = schema.validateUnchecked(jsonNode, false);

          // Print validation result
          if (report.isSuccess()) {
            log.info("YAML document {} is valid.", yamlFile.toFile().getAbsoluteFile());
          } else {
            log.error("YAML document {} is INVALID.", yamlFile.toFile().getAbsoluteFile());
            report.forEach(
                msg -> {
                  if (msg.getLogLevel().ordinal() > LogLevel.WARNING.ordinal()) {
                    log.error(msg.getMessage(), msg.asException());
                  }
                });
            throw new ValidationException(
                "YAML document " + yamlFile.toFile().getAbsoluteFile() + " is INVALID");
          }
        });
  }

  public static void validateData() {
    var patientRepo = TestDataJexlPojoToolbox.getPatientsRepository();
    var insuranceRepo = TestDataJexlPojoToolbox.getInsurancesRepository();
    var pkiRepo = new PkiRepository();

    log.info("Validating property values of patients...");

    var validationErrors =
        patientRepo.getPatients().entrySet().stream()
            .map(
                entry -> {
                  var patient = entry.getValue();

                  String identifier =
                      "Patient "
                          + entry.getKey()
                          + " with kvnr "
                          + patient.getPersonData().getKvnr();
                  if (!insuranceRepo
                      .getInsurances()
                      .containsKey(patient.getPersonData().getInsurance())) {
                    return identifier
                        + " has unknown insurance "
                        + patient.getPersonData().getInsurance();
                  }

                  List<String> cardErrors =
                      patient.getCards().stream()
                          .map(
                              card -> {
                                try {
                                  pkiRepo.getIdentityByIccsn(card.getIccsn());
                                } catch (Exception e) {
                                  return e.getMessage();
                                }
                                return null;
                              })
                          .filter(Objects::nonNull)
                          .toList();
                  if (!cardErrors.isEmpty()) {
                    return identifier
                        + " has invalid card refs: \n"
                        + String.join(", ", cardErrors);
                  }
                  return null;
                })
            .filter(Objects::nonNull)
            .toList();

    if (!validationErrors.isEmpty()) {
      validationErrors.forEach(log::error);
      throw new ValidationException("Validation failed - \n" + validationErrors + "\n");
    } else {
      log.info("All validations succeeded!");
    }
  }
}

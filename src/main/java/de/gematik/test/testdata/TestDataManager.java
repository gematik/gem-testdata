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
import de.gematik.rbellogger.data.RbelMultiMap;
import de.gematik.rbellogger.data.core.RbelMapFacet;
import de.gematik.rbellogger.data.core.RbelValueFacet;
import de.gematik.test.testdata.exceptions.TestDataInitializationException;
import de.gematik.test.tiger.common.config.ConfigurationValuePrecedence;
import de.gematik.test.tiger.common.config.TigerConfigurationException;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import de.gematik.test.tiger.common.jexl.TigerJexlExecutor;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.assertj.core.util.VisibleForTesting;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

@Slf4j
public class TestDataManager {
  public static final String TIGER_CONFIGURATION_BASE_PATH = "testdata";

  private static TestDataManager testDataManager;

  private final RbelElement testDataTreeRoot;

  public static void initialize() {
    initialize(null);
  }

  public static synchronized void initialize(File localFolder) {
    if (testDataManager == null) {
      testDataManager = new TestDataManager(localFolder);
    } else {
      log.warn("Test data manager already initialized. Ignoring call.");
    }
  }

  public static synchronized TestDataManager getTestDataManager() {
    if (testDataManager == null) {
      throw new TestDataInitializationException(
          "Test data manager not initialized. Call initialize() first.");
    }
    return testDataManager;
  }

  @VisibleForTesting
  static synchronized void reset() {
    testDataManager = null;
  }

  public static RbelElement getTestDataRoot() {
    return getTestDataManager().testDataTreeRoot;
  }

  private TestDataManager(File localRootFolder) {
    TigerGlobalConfiguration.initialize();
    readTestDataFromClassPath();
    readLocalTestData(localRootFolder);

    TigerJexlExecutor.registerAdditionalNamespace("td", TestDataJexlRbelToolbox.class);
    TigerJexlExecutor.registerAdditionalNamespace("pojo", TestDataJexlPojoToolbox.class);

    if (log.isDebugEnabled()) {
      log.debug("Testdata read in:");
      TigerGlobalConfiguration.readMap(TIGER_CONFIGURATION_BASE_PATH)
          .forEach((k, v) -> log.debug("  {} -> '{}'", k, v));
    }
    testDataTreeRoot = new RbelElement(null, null);
    testDataTreeRoot.addFacet(new RbelMapFacet(new RbelMultiMap<>()));

    TigerGlobalConfiguration.readMap(TIGER_CONFIGURATION_BASE_PATH)
        .forEach((key, value) -> createNodeIfNotExists(testDataTreeRoot, key, value));

    if (log.isTraceEnabled()) {
      log.debug("Tree\n" + testDataTreeRoot.printTreeStructure());
    }
  }

  private void readLocalTestData(File localRootFolder) {
    if (localRootFolder == null) {
      return;
    }
    if (!localRootFolder.exists() || !localRootFolder.isDirectory()) {
      log.warn(
          "Local testdata folder does not exist or is not a folder: {} IGNORING ...",
          localRootFolder.getAbsolutePath());
    } else {
      try (Stream<Path> files = Files.walk(Paths.get(localRootFolder.getAbsolutePath()))) {
        files
            .filter(Files::isRegularFile)
            .filter(path -> path.toString().toLowerCase().endsWith(".yaml"))
            .forEach(
                path -> {
                  try {
                    log.info("Reading from local testdata file: {}", path);
                    String yamlStr = Files.readString(path);
                    yamlStr = enrichWithFileContent(yamlStr, localRootFolder);
                    TigerGlobalConfiguration.readFromYaml(
                        yamlStr,
                        ConfigurationValuePrecedence.DEFAULTS,
                        TIGER_CONFIGURATION_BASE_PATH);
                  } catch (IOException
                      | FileSystemNotFoundException
                      | TigerConfigurationException
                      | YAMLException e) {
                    throw new TestDataInitializationException(
                        "Could not load local test data file: " + path, e);
                  }
                });
      } catch (IOException e) {
        throw new TestDataInitializationException(
            "Unexpected Error "
                + "while traversing through local testdata folder: "
                + localRootFolder.getAbsolutePath(),
            e);
      }
    }
  }

  private void readTestDataFromClassPath() {
    Map<String, String> testDataFiles = getYamlFilesFromClasspath("de.gematik.test.testdata");
    if (testDataFiles.isEmpty()) {
      throw new TestDataInitializationException("No test data yaml files found in classpath");
    } else {
      for (Map.Entry<String, String> file : testDataFiles.entrySet()) {
        try {
          final String yaml = enrichWithFileContent(file.getValue(), null);
          TigerGlobalConfiguration.readFromYaml(
              yaml, ConfigurationValuePrecedence.DEFAULTS, TIGER_CONFIGURATION_BASE_PATH);
        } catch (TigerConfigurationException | YAMLException e) {
          throw new TestDataInitializationException(
              "Could not load test data from classpath: " + file.getKey(), e);
        }
      }
    }
  }

  private String enrichWithFileContent(String yamlStr, File localRootFolder) {
    final Yaml yaml = new Yaml();
    final Map<String, Object> data = yaml.load(yamlStr);
    substituteFileContent(data, localRootFolder);
    return yaml.dump(data);
  }

  private void substituteFileContent(Map<String, Object> data, File localRootFolder) {
    final String FILE_KEY = "file";
    for (final Map.Entry<String, Object> entry : data.entrySet()) {
      if (entry.getKey().equals(FILE_KEY)) {
        String fileName = ((String) entry.getValue());
        String fileContent = readFileContent(fileName, localRootFolder);
        data.put(FILE_KEY, fileContent);
      } else if (entry.getValue() instanceof Map) {
        substituteFileContent((Map<String, Object>) entry.getValue(), localRootFolder);
      } else if (entry.getValue() instanceof List) {
        for (Object listEntry : (List) entry.getValue()) {
          if (listEntry instanceof Map) {
            substituteFileContent((Map<String, Object>) listEntry, localRootFolder);
          }
        }
      }
    }
  }

  private String readFileContent(String fileName, File localRootFolder) {
    try {
      if (localRootFolder == null) {
        return Files.readString(
            Paths.get(this.getClass().getResource(fileName).toURI()), Charset.defaultCharset());
      } else {
        return Files.readString(Paths.get(localRootFolder.getAbsolutePath(), fileName));
      }
    } catch (Exception e) {
      log.error("Error reading file: " + fileName, e);
      return "ERROR: " + e.getMessage();
    }
  }

  @SuppressWarnings("SameParameterValue")
  public Map<String, String> getYamlFilesFromClasspath(String packageName) {
    try {
      packageName = "/" + packageName.replace(".", "/");
      URL url = this.getClass().getResource(packageName);
      if (url == null) {
        throw new TestDataInitializationException(
            "Unable to read yaml file list from classpath for package " + packageName + " (NULL)");
      }
      URI uri = url.toURI();
      if (uri.getScheme().equals("jar")) {
        try (FileSystem fileSystem = FileSystems.newFileSystem(uri, Collections.emptyMap())) {
          return collectYamlResources(fileSystem.getPath(packageName));
        }
      } else {
        return collectYamlResources(Paths.get(uri));
      }
    } catch (URISyntaxException | IOException e) {
      throw new TestDataInitializationException(
          "Unable to read yaml file list from classpath for package " + packageName, e);
    }
  }

  private Map<String, String> collectYamlResources(Path rootPath) throws IOException {
    AtomicReference<Exception> exception = new AtomicReference<>();
    try (Stream<Path> walk = Files.walk(rootPath)) {
      Map<String, String> yamlResources = new HashMap<>();
      walk.filter(
              fileName ->
                  fileName.toString().endsWith(".yaml") || fileName.toString().endsWith(".yml"))
          .forEach(
              fileName -> {
                if (exception.get() == null) {
                  log.info("Reading classpath yaml " + fileName);
                  try {
                    yamlResources.put(
                        fileName.toString(), Files.readString(fileName, StandardCharsets.UTF_8));
                  } catch (IOException e) {
                    exception.set(e);
                  }
                }
              });
      if (exception.get() != null) {
        throw new TestDataInitializationException(
            "Failure while reading from classpath yaml", exception.get());
      }
      return yamlResources;
    }
  }

  private void createNodeIfNotExists(RbelElement root, String key, String value) {
    String[] keyParts = key.split("\\.");

    RbelMultiMap<RbelElement> children = root.getFacetOrFail(RbelMapFacet.class).getChildNodes();
    RbelElement newElem;
    if (!children.containsKey(keyParts[0])) {
      newElem = new RbelElement(null, root);
      newElem.addFacet(new RbelMapFacet(new RbelMultiMap<>()));
      children.put(keyParts[0], newElem);
    } else {
      newElem = children.get(keyParts[0]);
    }

    if (keyParts.length == 1) {
      if (newElem.hasFacet(RbelValueFacet.class)) {
        newElem.removeFacetsOfType(RbelValueFacet.class);
      }
      newElem.addFacet(RbelValueFacet.of(value));
    } else {
      createNodeIfNotExists(newElem, key.substring(keyParts[0].length() + 1), value);
    }
  }
}

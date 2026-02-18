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
import de.gematik.test.tiger.common.config.TigerConfigurationKey;
import de.gematik.test.tiger.common.config.TigerConfigurationKeyString;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import de.gematik.test.tiger.common.jexl.TigerJexlExecutor;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import lombok.extern.slf4j.Slf4j;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

@Slf4j
/*
 * Builds a {@link RbelElement} root for use with {@link TestDataManager}.
 */
class TestDataLoadStrategy {

  public static final String TIGER_CONFIGURATION_BASE_PATH = "testdata";

  TestDataLoadStrategy() {}

  static RbelElement init(
      @Nonnull final Set<Path> externalFolders, final boolean isLoadingFromClasspathEnabled) {
    final RbelElement testDataTreeRoot;
    final TestDataLoadStrategy testDataLoadStrategy = new TestDataLoadStrategy();
    TigerGlobalConfiguration.initialize();
    if (isLoadingFromClasspathEnabled) {
      testDataLoadStrategy.readTestDataFromClassPath();
    }
    externalFolders.forEach(e -> testDataLoadStrategy.readLocalTestData(e.toFile()));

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
        .forEach(
            (key, value) -> {
              final TigerConfigurationKey asTigerKey = new TigerConfigurationKey(key.split("\\."));
              testDataLoadStrategy.createNodeIfNotExists(testDataTreeRoot, asTigerKey, value);
            });

    if (log.isTraceEnabled()) {
      log.atTrace().addArgument(testDataTreeRoot::printTreeStructure);
    }

    return testDataTreeRoot;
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

  private void createNodeIfNotExists(
      final RbelElement startRoot, final TigerConfigurationKey startKey, final String value) {
    RbelElement parent = startRoot;
    for (int i = 0; i < startKey.size(); i++) {
      final TigerConfigurationKeyString rootKey = startKey.get(i);
      final RbelMultiMap<RbelElement> children =
          parent.getFacetOrFail(RbelMapFacet.class).getChildNodes();
      final RbelElement currentNode =
          children.computeIfAbsent(rootKey.getValue(), createNodeWithParent(parent));
      final boolean isLastNode = startKey.size() - 1 == i;
      if (isLastNode) {
        if (currentNode.hasFacet(RbelValueFacet.class)) {
          currentNode.removeFacetsOfType(RbelValueFacet.class);
        }
        currentNode.addFacet(RbelValueFacet.of(value));
      }

      parent = currentNode;
    }
  }

  private Function<String, RbelElement> createNodeWithParent(final RbelElement parent) {
    return unused -> {
      final RbelElement newNode = new RbelElement(null, parent);
      newNode.addFacet(new RbelMapFacet(new RbelMultiMap<>()));
      return newNode;
    };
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
        return readFileContentFromClasspath(fileName);
      }
      return Files.readString(Path.of(localRootFolder.getAbsolutePath(), fileName));
    } catch (Exception e) {
      log.error("Error reading file: " + fileName, e);
      return "ERROR: " + e.getMessage();
    }
  }

  private String readFileContentFromClasspath(final String fileName) throws IOException {
    try (InputStream resourceAsStream = this.getClass().getResourceAsStream(fileName)) {
      if (resourceAsStream == null) {
        throw new TestDataInitializationException(
            "Unable to open InputStream for file '%s'".formatted(fileName));
      }
      return new String(resourceAsStream.readAllBytes(), Charset.defaultCharset());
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
}

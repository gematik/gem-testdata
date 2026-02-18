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

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import com.fasterxml.jackson.databind.type.MapType;
import de.gematik.rbellogger.data.RbelElement;
import de.gematik.rbellogger.util.RbelPathAble;
import de.gematik.test.testdata.exceptions.NoSuchTestDataException;
import de.gematik.test.testdata.exceptions.TestDataInitializationException;
import de.gematik.test.testdata.model.Patient;
import de.gematik.test.tiger.common.config.TigerConfigurationException;
import de.gematik.test.tiger.common.config.TigerGlobalConfiguration;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.CheckForNull;
import javax.annotation.Nonnull;
import lombok.extern.slf4j.Slf4j;
import org.assertj.core.util.VisibleForTesting;

@Slf4j
public class TestDataManager {

  public static final String TIGER_CONFIGURATION_BASE_PATH = "testdata";
  public static final String ALREADY_INITIALIZED =
      "Test data manager already initialized. Ignoring call.";

  private static TestDataManager testDataManager;

  private final RbelElement testDataTreeRoot;

  public static void initialize() {
    initializeWithClasspath(Set.of());
  }

  /**
   * @Deprecated Use either {@link TestDataManager#initializeWithClasspath(Set)} for old behaviour
   * or {@link TestDataManager#initializeWithoutClasspath(Set)} if you don't want to load data from
   * the classpath.
   */
  public static synchronized void initialize(@CheckForNull final File localFolder) {
    if (testDataManager == null) {
      if (localFolder == null) {
        initializeWithClasspath(Set.of());
      } else {
        initializeWithClasspath(Set.of(localFolder.toPath()));
      }
    } else {
      log.warn(ALREADY_INITIALIZED);
    }
  }

  public static synchronized TestDataManager initializeWithClasspath(
      @Nonnull final Set<Path> locations) {
    if (testDataManager == null) {
      testDataManager = new TestDataManager(locations, true);
    } else {
      log.warn(ALREADY_INITIALIZED);
    }
    return testDataManager;
  }

  public static synchronized void initializeWithoutClasspath(final Set<Path> locations) {
    if (testDataManager == null) {
      testDataManager = new TestDataManager(locations, false);
    } else {
      log.warn(ALREADY_INITIALIZED);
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

  private TestDataManager(
      @Nonnull final Set<Path> externalFolders, final boolean isLoadingFromClasspathEnabled) {
    this.testDataTreeRoot =
        TestDataLoadStrategy.init(externalFolders, isLoadingFromClasspathEnabled);
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if no value can be
   *     extracted
   */
  @Nonnull
  public String getString(@Nonnull final String rbelPath) {
    try {
      final String resolvedPath = rbelToInternalPath(rbelPath);
      return TigerGlobalConfiguration.readString(resolvedPath);
    } catch (TigerConfigurationException e) {
      throw new NoSuchTestDataException("No test data found for path '%s'.".formatted(rbelPath), e);
    }
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if no value can be
   *     extracted
   */
  public int getInteger(@Nonnull final String rbelPath) {
    try {
      final String resolvedPath = rbelToInternalPath(rbelPath);
      return TigerGlobalConfiguration.readIntegerOptional(resolvedPath)
          .orElseThrow(NoSuchTestDataException.forPath(rbelPath));
    } catch (final NumberFormatException e) {
      throw new NoSuchTestDataException(
          "Data for path '%s' can't be parsed as integer.".formatted(rbelPath), e);
    }
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if no value can be
   *     extracted
   */
  @Nonnull
  public <C> C getClass(@Nonnull final String rbelPath, @Nonnull final Class<C> clazz) {
    try {
      final String resolvedPath = rbelToInternalPath(rbelPath);
      return TigerGlobalConfiguration.instantiateConfigurationBean(clazz, resolvedPath)
          .orElseThrow(NoSuchTestDataException.forPath(rbelPath));
    } catch (final TigerConfigurationException e) {
      throw new NoSuchTestDataException(
          "Can't get data for class '%s' and path '%s'.".formatted(clazz.getName(), rbelPath), e);
    }
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}. The
   *     path shall point to a list element.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if no value can be
   *     extracted
   */
  @Nonnull
  public <C> List<C> getClasses(@Nonnull final String rbelPath, @Nonnull final Class<C> clazz) {
    final ObjectMapper objectMapper = TigerGlobalConfiguration.getObjectMapper();
    final CollectionType collectionType =
        objectMapper.getTypeFactory().constructCollectionType(List.class, clazz);
    try {
      final String resolvedPath = rbelToInternalPath(rbelPath);
      return TigerGlobalConfiguration.instantiateConfigurationBean(collectionType, resolvedPath);
    } catch (final TigerConfigurationException e) {
      throw NoSuchTestDataException.forPath(rbelPath, e);
    }
  }

  /**
   * @param rbelPath Shall point to a list of elements. See {@link #getClasses(String, Class)} for
   *     an alternative.
   */
  public <C> List<C> getClassesFromList(
      @Nonnull final String rbelPath, @Nonnull final Class<C> clazz) {
    final ObjectMapper objectMapper = TigerGlobalConfiguration.getObjectMapper();
    final JavaType javaType = objectMapper.getTypeFactory().constructType(clazz);
    try {
      final Set<String> resolvedPaths = rbelToMultiplePaths(rbelPath);
      return resolvedPaths.stream()
          .map(path -> TigerGlobalConfiguration.<C>instantiateConfigurationBean(javaType, path))
          .toList();
    } catch (final TigerConfigurationException e) {
      throw NoSuchTestDataException.forPath(rbelPath, e);
    }
  }

  @Nonnull
  private static String rbelToInternalPath(final @Nonnull String rbelPath) {
    final RbelElement elementByPath = TestDataQuery.findElementByPath(rbelPath);
    return prependTestData(elementByPath.findNodePath());
  }

  @Nonnull
  private static String prependTestData(@Nonnull final String str) {
    return "testdata." + str;
  }

  @Nonnull
  private static Set<String> rbelToMultiplePaths(final @Nonnull String rbelPath) {
    return TestDataQuery.findElementsByPath(rbelPath).stream()
        .map(RbelPathAble::findNodePath)
        .map(TestDataManager::prependTestData)
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if no value can be
   *     extracted
   */
  @Nonnull
  public <C> Map<String, C> getClassesAsMap(
      @Nonnull final String rbelPath, @Nonnull final Class<C> clazz) {
    try {
      final MapType mapType =
          TigerGlobalConfiguration.getObjectMapper()
              .getTypeFactory()
              .constructMapType(Map.class, String.class, clazz);
      return TigerGlobalConfiguration.instantiateConfigurationBean(mapType, rbelPath);
    } catch (final Exception e) {
      // Jackson does throw MismatchedInputException in case it can't parse data.
      // The compiler doesn't see that, so we have to catch Exception here.
      // Now we can let the user know there was a problem, without revealing underlying Jackson
      // exceptions.
      throw NoSuchTestDataException.forPath(rbelPath, e);
    }
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if no value can be
   *     extracted
   */
  @Nonnull
  public Patient getPatient(@Nonnull final String rbelPath) {
    return getClass(rbelPath, Patient.class);
  }

  /**
   * @param rbelPath The path expression based on {@link TestDataManager#getTestDataRoot()}.
   * @throws de.gematik.test.testdata.exceptions.NoSuchTestDataException if path doesn't exist, data
   *     can't be parsed or no data is found below path
   */
  @Nonnull
  public Map<String, Patient> getPatients(@Nonnull final String rbelPath) {
    return getClassesAsMap(rbelPath, Patient.class);
  }
}

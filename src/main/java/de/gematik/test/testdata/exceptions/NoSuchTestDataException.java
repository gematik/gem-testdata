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
package de.gematik.test.testdata.exceptions;

import java.util.function.Supplier;
import javax.annotation.Nonnull;

public class NoSuchTestDataException extends RuntimeException {
  public NoSuchTestDataException(String message) {
    super(message);
  }

  public NoSuchTestDataException(String message, Exception e) {
    super(message, e);
  }

  @Nonnull
  public static Supplier<NoSuchTestDataException> forPath(@Nonnull final String path) {
    return () -> new NoSuchTestDataException("No test data found for path '%s'.".formatted(path));
  }

  @Nonnull
  public static NoSuchTestDataException forPath(
      @Nonnull final String path, @Nonnull final Exception e) {
    return new NoSuchTestDataException("No test data found for path '%s'.".formatted(path), e);
  }
}

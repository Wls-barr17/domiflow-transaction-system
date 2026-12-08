package co.domiflow.api.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StrongPasswordValidatorTest {
  @ParameterizedTest
  @ValueSource(strings = { "Demo1234", "DomiDemo2026!", "contraseña9", "abcdefg1" })
  void acceptsStrongPasswords(String value) {
    assertThat(StrongPasswordValidator.isStrong(value)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = { "short1", "onlyletters", "1234567890", "        ",
    "a1aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" })
  void rejectsWeakPasswords(String value) {
    assertThat(StrongPasswordValidator.isStrong(value)).isFalse();
  }

  @org.junit.jupiter.api.Test
  void nullIsLeftToNotBlank() {
    assertThat(new StrongPasswordValidator().isValid(null, null)).isTrue();
  }
}

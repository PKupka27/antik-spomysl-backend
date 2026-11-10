package cz.antik.newsletter.runner.pofil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PFLPasswordMigrationRunnerTest {

    @Test
    void isBCrypt_detectsKnownPrefixes() {
        assertThat(PFLPasswordMigrationRunner.isBCrypt("$2a$10$someHash")).isTrue();
        assertThat(PFLPasswordMigrationRunner.isBCrypt("$2b$12$someHash")).isTrue();
        assertThat(PFLPasswordMigrationRunner.isBCrypt("$2y$10$someHash")).isTrue();
    }

    @Test
    void isBCrypt_rejectsPlaintext() {
        assertThat(PFLPasswordMigrationRunner.isBCrypt("heslo123")).isFalse();
        assertThat(PFLPasswordMigrationRunner.isBCrypt("")).isFalse();
        assertThat(PFLPasswordMigrationRunner.isBCrypt(null)).isFalse();
    }
}

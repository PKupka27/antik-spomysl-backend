package cz.antik.newsletter.service.vykup;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VykupNumbersTest {

    @Test
    void documentNumberFormat() {
        assertThat(VykupNumbers.documentNumber(2027, 1)).isEqualTo("P27001");
        assertThat(VykupNumbers.documentNumber(2027, 42)).isEqualTo("P27042");
        assertThat(VykupNumbers.documentNumber(2027, 999)).isEqualTo("P27999");
        assertThat(VykupNumbers.documentNumber(2030, 7)).isEqualTo("P30007");
    }

    @Test
    void documentSeqOverflowIsRejectedWith400() {
        assertThatThrownBy(() -> VykupNumbers.documentNumber(2027, 1000))
            .isInstanceOf(VykupValidationException.class)
            .hasMessageContaining("vyčerpaná")
            .hasMessageContaining("2027");
    }

    @Test
    void itemCodeFormat() {
        assertThat(VykupNumbers.itemCode(1)).isEqualTo("00001");
        assertThat(VykupNumbers.itemCode(66574)).isEqualTo("66574");
        assertThat(VykupNumbers.itemCode(99999)).isEqualTo("99999");
    }

    @Test
    void itemIdOverflowIsRejected() {
        assertThatThrownBy(() -> VykupNumbers.itemCode(100_000))
            .isInstanceOf(VykupValidationException.class)
            .hasMessageContaining("vyčerpaná");
    }

    @Test
    void nonPositiveValuesAreRejected() {
        assertThatThrownBy(() -> VykupNumbers.documentNumber(2027, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VykupNumbers.itemCode(0)).isInstanceOf(IllegalArgumentException.class);
    }
}

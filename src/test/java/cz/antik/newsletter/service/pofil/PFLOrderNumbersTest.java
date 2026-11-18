package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PFLOrderNumbersTest {

    private static final int PREFIX = 9;
    private static final int FROM_YEAR = 2027;

    @Test
    void oldFormat_2026_38() {
        assertThat(PFLOrderNumbers.format(2026, 38, PREFIX, FROM_YEAR)).isEqualTo("202600038");
    }

    @Test
    void newFormat_2027_1() {
        assertThat(PFLOrderNumbers.format(2027, 1, PREFIX, FROM_YEAR)).isEqualTo("92700001");
    }

    @Test
    void newFormat_2028_12345() {
        assertThat(PFLOrderNumbers.format(2028, 12345, PREFIX, FROM_YEAR)).isEqualTo("92812345");
    }

    @Test
    void newFormat_2027_100000_seqOverflow() {
        // seq > 99999 → 6 digits, total 9 chars — still within limit
        assertThat(PFLOrderNumbers.format(2027, 100000, PREFIX, FROM_YEAR)).isEqualTo("927100000");
    }

    @Test
    void newFormat_allResults_lengthAtMost10() {
        assertThat(PFLOrderNumbers.format(2026, 1, PREFIX, FROM_YEAR)).hasSizeLessThanOrEqualTo(10);
        assertThat(PFLOrderNumbers.format(2026, 99999, PREFIX, FROM_YEAR)).hasSizeLessThanOrEqualTo(10);
        assertThat(PFLOrderNumbers.format(2027, 1, PREFIX, FROM_YEAR)).hasSizeLessThanOrEqualTo(10);
        assertThat(PFLOrderNumbers.format(2027, 9999999, PREFIX, FROM_YEAR)).hasSizeLessThanOrEqualTo(10);
    }

    @Test
    void newFormat_allResults_onlyDigits() {
        assertThat(PFLOrderNumbers.format(2026, 1, PREFIX, FROM_YEAR)).matches("\\d+");
        assertThat(PFLOrderNumbers.format(2027, 1, PREFIX, FROM_YEAR)).matches("\\d+");
        assertThat(PFLOrderNumbers.format(2028, 1, PREFIX, FROM_YEAR)).matches("\\d+");
    }

    @Test
    void newFormat_doesNotStartWith20orZero() {
        String n2027 = PFLOrderNumbers.format(2027, 1, PREFIX, FROM_YEAR);
        assertThat(n2027).doesNotStartWith("20");
        assertThat(n2027).doesNotStartWith("0");
    }

    @Test
    void newFormat_exceeds10Digits_throws() {
        // prefix(1) + yy(2) + seq(8) = 11 → throws
        assertThatThrownBy(() -> PFLOrderNumbers.format(2027, 10_000_000L, PREFIX, FROM_YEAR))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("10 digits");
    }

    @Test
    void oldFormat_firstOrder_paddedTo5Digits() {
        assertThat(PFLOrderNumbers.format(2026, 1, PREFIX, FROM_YEAR)).isEqualTo("202600001");
    }

    @Test
    void oldFormat_onlyDigits() {
        assertThat(PFLOrderNumbers.format(2026, 37, PREFIX, FROM_YEAR)).matches("\\d+");
    }
}

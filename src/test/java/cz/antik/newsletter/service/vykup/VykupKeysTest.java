package cz.antik.newsletter.service.vykup;

import org.junit.jupiter.api.Test;

import cz.antik.newsletter.model.vykup.dao.SignatureType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VykupKeysTest {

    @Test
    void photoKey() {
        assertThat(VykupKeys.photoKey("P27001", "66574", 1)).isEqualTo("P27001_66574_1.jpg");
        assertThat(VykupKeys.photoKey("P27001", "00001", 12)).isEqualTo("P27001_00001_12.jpg");
    }

    @Test
    void photoKeyRejectsInvalidParts() {
        assertThatThrownBy(() -> VykupKeys.photoKey("../x", "66574", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VykupKeys.photoKey("P27001", "6657", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VykupKeys.photoKey("P27001", "66574", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void signatureKey() {
        assertThat(VykupKeys.signatureKey("P27001", SignatureType.SELLER)).isEqualTo("P27001_signature_seller.png");
        assertThat(VykupKeys.signatureKey("P27001", SignatureType.CASH_RECEIPT)).isEqualTo("P27001_signature_cash.png");
    }

    @Test
    void photoOrderForOwnKey() {
        assertThat(VykupKeys.photoOrderFor("P27001_66574_3.jpg", "P27001", "66574")).hasValue(3);
    }

    @Test
    void photoOrderRejectsForeignKeys() {
        assertThat(VykupKeys.photoOrderFor("P27002_66574_3.jpg", "P27001", "66574")).isEmpty(); // jiná příjemka
        assertThat(VykupKeys.photoOrderFor("P27001_66575_3.jpg", "P27001", "66574")).isEmpty(); // jiná položka
        assertThat(VykupKeys.photoOrderFor("P27001_66574_3.png", "P27001", "66574")).isEmpty();
        assertThat(VykupKeys.photoOrderFor("x/P27001_66574_3.jpg", "P27001", "66574")).isEmpty();
        assertThat(VykupKeys.photoOrderFor("P27001_66574_0.jpg", "P27001", "66574")).isEmpty();
        assertThat(VykupKeys.photoOrderFor(null, "P27001", "66574")).isEmpty();
    }

    @Test
    void signatureKeyOwnership() {
        assertThat(VykupKeys.isSignatureKeyFor("P27001_signature_seller.png", "P27001", SignatureType.SELLER)).isTrue();
        assertThat(VykupKeys.isSignatureKeyFor("P27001_signature_cash.png", "P27001", SignatureType.SELLER)).isFalse();
        assertThat(VykupKeys.isSignatureKeyFor("P27002_signature_seller.png", "P27001", SignatureType.SELLER)).isFalse();
        assertThat(VykupKeys.isSignatureKeyFor(null, "P27001", SignatureType.SELLER)).isFalse();
    }

    @Test
    void archiveKeyPatterns() {
        assertThat(VykupKeys.isPhotoKey("P27001_66574_1.jpg")).isTrue();
        assertThat(VykupKeys.isPhotoKey("P27001_signature_seller.png")).isFalse();
        assertThat(VykupKeys.isPhotoKey("1735000000123.jpg")).isFalse();
        assertThat(VykupKeys.isArchiveKey("P27001_66574_1.jpg")).isTrue();
        assertThat(VykupKeys.isArchiveKey("P27001_signature_cash.png")).isTrue();
        assertThat(VykupKeys.isArchiveKey("P27001_signature_other.png")).isFalse();
        assertThat(VykupKeys.isArchiveKey("categories/icons/a.png")).isFalse();
        assertThat(VykupKeys.isArchiveKey(null)).isFalse();
    }
}

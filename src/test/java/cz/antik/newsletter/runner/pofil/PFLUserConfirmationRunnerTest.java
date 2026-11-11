package cz.antik.newsletter.runner.pofil;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;

class PFLUserConfirmationRunnerTest {

    // ─── isValidEmail ─────────────────────────────────────────────────────────

    @Test
    void isValidEmail_acceptsNormalAddress() {
        assertThat(PFLUserConfirmationRunner.isValidEmail("user@example.com")).isTrue();
        assertThat(PFLUserConfirmationRunner.isValidEmail("  user@example.com  ")).isTrue(); // trimmed
        assertThat(PFLUserConfirmationRunner.isValidEmail("a@b.cz")).isTrue();
    }

    @Test
    void isValidEmail_rejectsNull() {
        assertThat(PFLUserConfirmationRunner.isValidEmail(null)).isFalse();
    }

    @Test
    void isValidEmail_rejectsBlank() {
        assertThat(PFLUserConfirmationRunner.isValidEmail("")).isFalse();
        assertThat(PFLUserConfirmationRunner.isValidEmail("   ")).isFalse();
    }

    @Test
    void isValidEmail_rejectsMissingAt() {
        assertThat(PFLUserConfirmationRunner.isValidEmail("userexample.com")).isFalse();
    }

    @Test
    void isValidEmail_rejectsEmptyLocalPart() {
        assertThat(PFLUserConfirmationRunner.isValidEmail("@example.com")).isFalse();
    }

    @Test
    void isValidEmail_rejectsDomainWithoutDot() {
        assertThat(PFLUserConfirmationRunner.isValidEmail("user@localhost")).isFalse();
        assertThat(PFLUserConfirmationRunner.isValidEmail("user@a")).isFalse();
    }

    // ─── filterCandidates — single-condition exclusions ───────────────────────

    @Test
    void filter_excludedId_isNotEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(42).email("user@example.com").build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of(42));

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.excludedById()).isEqualTo(1);
        assertThat(result.alreadySent()).isEqualTo(0);
        assertThat(result.invalidEmail()).isEqualTo(0);
        assertThat(result.eligible()).isEmpty();
    }

    @Test
    void filter_alreadySent_isNotEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(1).email("user@example.com")
            .announcementSentAt(1_700_000_000L).build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.alreadySent()).isEqualTo(1);
        assertThat(result.eligible()).isEmpty();
    }

    @Test
    void filter_invalidEmail_isNotEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(2).email("not-an-email").build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.invalidEmail()).isEqualTo(1);
        assertThat(result.eligible()).isEmpty();
    }

    @Test
    void filter_nullEmail_isNotEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(3).email(null).build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.invalidEmail()).isEqualTo(1);
        assertThat(result.eligible()).isEmpty();
    }

    // ─── filterCandidates — emailBounced users are EXCLUDED ──────────────────

    @Test
    void filter_bouncedHard_isNotEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(10).email("hard@example.com")
            .emailBounced(true).emailBounceType("hard").build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.bounced()).isEqualTo(1);
        assertThat(result.eligible()).isEmpty();
        assertThat(result.invalidEmail()).isEqualTo(0);
    }

    @Test
    void filter_bouncedComplaint_isNotEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(11).email("complaint@example.com")
            .emailBounced(true).emailBounceType("complaint").build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.bounced()).isEqualTo(1);
        assertThat(result.eligible()).isEmpty();
    }

    @Test
    void filter_notBounced_isEligible() {
        PFLUserDAO user = PFLUserDAO.builder().id(12).email("ok@example.com")
            .emailBounced(false).build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.bounced()).isEqualTo(0);
        assertThat(result.eligible()).hasSize(1);
    }

    @Test
    void filter_bouncedNull_isEligible() {
        // emailBounced=null means not bounced (legacy documents without the field)
        PFLUserDAO user = PFLUserDAO.builder().id(13).email("legacy@example.com")
            .emailBounced(null).build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.bounced()).isEqualTo(0);
        assertThat(result.eligible()).hasSize(1);
    }

    // ─── filterCandidates — users WITHOUT password / lastLoginAt are INCLUDED ─

    @Test
    void filter_noPasswordNoLogin_isEligible() {
        // Key behavioral change: users with no password or no login history must be included.
        PFLUserDAO user = PFLUserDAO.builder().id(5).email("newbie@example.com")
            .password(null).lastLoginAt(null).build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of());

        assertThat(result.eligible()).hasSize(1);
        assertThat(result.eligible().get(0).getId()).isEqualTo(5);
    }

    // ─── filterCandidates — priority order (excludeId takes precedence) ───────

    @Test
    void filter_excludedIdTakesPrecedenceOverInvalidEmail() {
        // Even if email is invalid, it must be counted as excludedById, not invalidEmail
        PFLUserDAO user = PFLUserDAO.builder().id(99).email("bad").build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of(99));

        assertThat(result.excludedById()).isEqualTo(1);
        assertThat(result.invalidEmail()).isEqualTo(0);
    }

    @Test
    void filter_excludedIdTakesPrecedenceOverAlreadySent() {
        PFLUserDAO user = PFLUserDAO.builder().id(99).email("user@example.com")
            .announcementSentAt(1_700_000_000L).build();

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(user), Set.of(99));

        assertThat(result.excludedById()).isEqualTo(1);
        assertThat(result.alreadySent()).isEqualTo(0);
    }

    // ─── filterCandidates — mixed candidates ─────────────────────────────────

    @Test
    void filter_mixedCandidates_countsAreCorrect() {
        List<PFLUserDAO> users = List.of(
            PFLUserDAO.builder().id(1).email("ok@example.com").build(),                        // eligible
            PFLUserDAO.builder().id(2).email("ok2@example.com").build(),                       // eligible (no pwd/login)
            PFLUserDAO.builder().id(3).email("bad-email").build(),                             // invalidEmail
            PFLUserDAO.builder().id(4).email("ok3@example.com")
                .announcementSentAt(1_700_000_000L).build(),                                  // alreadySent
            PFLUserDAO.builder().id(5).email("excluded@example.com").build()                   // excludedById
        );

        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(users, Set.of(5));

        assertThat(result.total()).isEqualTo(5);
        assertThat(result.excludedById()).isEqualTo(1);
        assertThat(result.alreadySent()).isEqualTo(1);
        assertThat(result.bounced()).isEqualTo(0);
        assertThat(result.invalidEmail()).isEqualTo(1);
        assertThat(result.eligible()).hasSize(2);
        assertThat(result.eligible()).extracting(PFLUserDAO::getId).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void filter_emptyList_returnsZeroEverything() {
        PFLUserConfirmationRunner.FilterResult result =
            PFLUserConfirmationRunner.filterCandidates(List.of(), Set.of());

        assertThat(result.total()).isEqualTo(0);
        assertThat(result.excludedById()).isEqualTo(0);
        assertThat(result.alreadySent()).isEqualTo(0);
        assertThat(result.invalidEmail()).isEqualTo(0);
        assertThat(result.eligible()).isEmpty();
    }
}

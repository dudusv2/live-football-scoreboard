package com.sportradar.scoreboard;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScoreboardTest {

    private final Scoreboard scoreboard = new Scoreboard();

    @Nested
    class StartMatch {

        @Test
        void startsMatchWithZeroScore() {
            Match match = scoreboard.startMatch("Mexico", "Canada");

            assertThat(match).isEqualTo(new Match("Mexico", "Canada", 0, 0));
        }

        @Test
        void trimsTeamNames() {
            Match match = scoreboard.startMatch("  Mexico ", " Canada");

            assertThat(match).isEqualTo(new Match("Mexico", "Canada", 0, 0));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "\t"})
        void rejectsBlankTeamName(String blank) {
            assertThatThrownBy(() -> scoreboard.startMatch(blank, "Canada"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> scoreboard.startMatch("Mexico", blank))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsTeamPlayingAgainstItself() {
            assertThatThrownBy(() -> scoreboard.startMatch("Mexico", " Mexico "))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsSameMatchStartedTwice() {
            scoreboard.startMatch("Mexico", "Canada");

            assertThatThrownBy(() -> scoreboard.startMatch("Mexico", "Canada"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("Mexico");
        }

        @Test
        void rejectsTeamAlreadyPlayingAnotherMatch() {
            scoreboard.startMatch("Mexico", "Canada");

            assertThatThrownBy(() -> scoreboard.startMatch("Spain", "Canada"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("Canada");
        }

        @Test
        void allowsTeamToPlayAgainAfterItsMatchFinished() {
            scoreboard.startMatch("Mexico", "Canada");
            scoreboard.finishMatch("Mexico", "Canada");

            assertThat(scoreboard.startMatch("Canada", "Mexico"))
                    .isEqualTo(new Match("Canada", "Mexico", 0, 0));
        }
    }

    @Nested
    class UpdateScore {

        @Test
        void replacesScoreWithAbsoluteValues() {
            scoreboard.startMatch("Mexico", "Canada");
            scoreboard.updateScore("Mexico", "Canada", 0, 1);

            Match updated = scoreboard.updateScore("Mexico", "Canada", 0, 5);

            assertThat(updated).isEqualTo(new Match("Mexico", "Canada", 0, 5));
            assertThat(scoreboard.finishMatch("Mexico", "Canada")).isEqualTo(updated);
        }

        @Test
        void allowsScoreCorrectionDownwards() {
            scoreboard.startMatch("Mexico", "Canada");
            scoreboard.updateScore("Mexico", "Canada", 1, 1);

            assertThat(scoreboard.updateScore("Mexico", "Canada", 0, 1))
                    .isEqualTo(new Match("Mexico", "Canada", 0, 1));
        }

        @Test
        void rejectsNegativeScore() {
            scoreboard.startMatch("Mexico", "Canada");

            assertThatThrownBy(() -> scoreboard.updateScore("Mexico", "Canada", -1, 0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> scoreboard.updateScore("Mexico", "Canada", 0, -1))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsMatchNotInProgress() {
            assertThatThrownBy(() -> scoreboard.updateScore("Mexico", "Canada", 1, 0))
                    .isInstanceOf(MatchNotFoundException.class);
        }

        @Test
        void rejectsTeamsInSwappedOrder() {
            scoreboard.startMatch("Mexico", "Canada");

            assertThatThrownBy(() -> scoreboard.updateScore("Canada", "Mexico", 1, 0))
                    .isInstanceOf(MatchNotFoundException.class);
        }
    }

    @Nested
    class FinishMatch {

        @Test
        void returnsFinalScore() {
            scoreboard.startMatch("Spain", "Brazil");
            scoreboard.updateScore("Spain", "Brazil", 10, 2);

            assertThat(scoreboard.finishMatch("Spain", "Brazil"))
                    .isEqualTo(new Match("Spain", "Brazil", 10, 2));
        }

        @Test
        void removesMatchFromScoreboard() {
            scoreboard.startMatch("Spain", "Brazil");
            scoreboard.finishMatch("Spain", "Brazil");

            assertThatThrownBy(() -> scoreboard.updateScore("Spain", "Brazil", 1, 0))
                    .isInstanceOf(MatchNotFoundException.class);
        }

        @Test
        void rejectsMatchNotInProgress() {
            assertThatThrownBy(() -> scoreboard.finishMatch("Spain", "Brazil"))
                    .isInstanceOf(MatchNotFoundException.class)
                    .hasMessage("No match in progress between Spain and Brazil");
        }
    }
}

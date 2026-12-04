package com.sportradar.scoreboard;

import com.sportradar.scoreboard.exception.MatchNotFoundException;
import com.sportradar.scoreboard.exception.TeamAlreadyPlayingException;
import com.sportradar.scoreboard.model.Match;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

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

    @Nested
    class GetSummary {

        @Test
        void isEmptyWhenNoMatchIsInProgress() {
            assertThat(scoreboard.getSummary()).isEmpty();
        }

        @Test
        void ordersMatchesFromExampleScenario() {
            startWithScore("Mexico", "Canada", 0, 5);
            startWithScore("Spain", "Brazil", 10, 2);
            startWithScore("Germany", "France", 2, 2);
            startWithScore("Uruguay", "Italy", 6, 6);
            startWithScore("Argentina", "Australia", 3, 1);

            assertThat(scoreboard.getSummary())
                    .extracting(Match::toString)
                    .containsExactly(
                            "Uruguay 6 - Italy 6",
                            "Spain 10 - Brazil 2",
                            "Mexico 0 - Canada 5",
                            "Argentina 3 - Australia 1",
                            "Germany 2 - France 2");
        }

        @Test
        void ordersTiesByStartTimeNotByLastScoreUpdate() {
            scoreboard.startMatch("Mexico", "Canada");
            scoreboard.startMatch("Spain", "Brazil");
            scoreboard.updateScore("Spain", "Brazil", 1, 0);
            scoreboard.updateScore("Mexico", "Canada", 0, 1);

            assertThat(scoreboard.getSummary())
                    .extracting(Match::homeTeam)
                    .containsExactly("Spain", "Mexico");
        }

        @Test
        void keepsStartOrderWhenScoreIsCorrectedBackToTie() {
            scoreboard.startMatch("Mexico", "Canada");
            scoreboard.startMatch("Spain", "Brazil");
            scoreboard.updateScore("Mexico", "Canada", 1, 0);
            scoreboard.updateScore("Mexico", "Canada", 0, 0);

            assertThat(scoreboard.getSummary())
                    .extracting(Match::homeTeam)
                    .containsExactly("Spain", "Mexico");
        }

        @Test
        void excludesFinishedMatches() {
            startWithScore("Mexico", "Canada", 0, 5);
            startWithScore("Spain", "Brazil", 10, 2);
            scoreboard.finishMatch("Spain", "Brazil");

            assertThat(scoreboard.getSummary())
                    .extracting(Match::homeTeam, Match::awayTeam)
                    .containsExactly(tuple("Mexico", "Canada"));
        }

        @Test
        void ordersCorrectlyWhenTotalsExceedIntRange() {
            startWithScore("Mexico", "Canada", Integer.MAX_VALUE, 1);
            startWithScore("Spain", "Brazil", 1, 0);

            assertThat(scoreboard.getSummary())
                    .extracting(Match::homeTeam)
                    .containsExactly("Mexico", "Spain");
        }

        @Test
        void ordersMixedScoresAndTiesTogether() {
            startWithScore("A1", "A2", 1, 1);
            startWithScore("B1", "B2", 3, 0);
            startWithScore("C1", "C2", 2, 0);
            startWithScore("D1", "D2", 0, 3);
            startWithScore("E1", "E2", 0, 0);

            assertThat(scoreboard.getSummary())
                    .extracting(Match::homeTeam)
                    .containsExactly("D1", "B1", "C1", "A1", "E1");
        }

        @Test
        void returnsSnapshotThatIsNotAffectedByLaterUpdates() {
            scoreboard.startMatch("Mexico", "Canada");
            var summary = scoreboard.getSummary();

            scoreboard.updateScore("Mexico", "Canada", 1, 0);
            scoreboard.startMatch("Spain", "Brazil");

            assertThat(summary).containsExactly(new Match("Mexico", "Canada", 0, 0));
        }

        @Test
        void returnsUnmodifiableList() {
            scoreboard.startMatch("Mexico", "Canada");

            assertThatThrownBy(() -> scoreboard.getSummary().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class FindMatchByTeam {

        @Test
        void findsMatchByHomeTeam() {
            startWithScore("Spain", "Brazil", 10, 2);

            assertThat(scoreboard.findMatchByTeam("Spain"))
                    .contains(new Match("Spain", "Brazil", 10, 2));
        }

        @Test
        void findsMatchByAwayTeam() {
            scoreboard.startMatch("Mexico", "Canada");
            startWithScore("Spain", "Brazil", 10, 2);

            assertThat(scoreboard.findMatchByTeam(" Brazil "))
                    .contains(new Match("Spain", "Brazil", 10, 2));
        }

        @Test
        void returnsEmptyWhenTeamIsNotPlaying() {
            scoreboard.startMatch("Mexico", "Canada");

            assertThat(scoreboard.findMatchByTeam("Spain")).isEmpty();
        }

        @Test
        void returnsEmptyAfterTeamsMatchFinished() {
            scoreboard.startMatch("Mexico", "Canada");
            scoreboard.finishMatch("Mexico", "Canada");

            assertThat(scoreboard.findMatchByTeam("Mexico")).isEmpty();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" "})
        void rejectsBlankTeamName(String blank) {
            assertThatThrownBy(() -> scoreboard.findMatchByTeam(blank))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private void startWithScore(String homeTeam, String awayTeam, int homeScore, int awayScore) {
        scoreboard.startMatch(homeTeam, awayTeam);
        scoreboard.updateScore(homeTeam, awayTeam, homeScore, awayScore);
    }
}

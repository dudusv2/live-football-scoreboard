package com.sportradar.scoreboard.model;

import com.sportradar.scoreboard.Scoreboard;

/**
 * Immutable snapshot of a match at the moment it was read from the {@link Scoreboard}.
 *
 * @param homeTeam  name of the home team
 * @param awayTeam  name of the away team
 * @param homeScore goals scored by the home team
 * @param awayScore goals scored by the away team
 */
public record Match(String homeTeam, String awayTeam, int homeScore, int awayScore) {

    /**
     * Trims the team names and validates the arguments.
     *
     * @throws IllegalArgumentException if a team name is null or blank, or a score is negative
     */
    public Match {
        homeTeam = requireName(homeTeam, "Home team");
        awayTeam = requireName(awayTeam, "Away team");
        requireNonNegative(homeScore, "Home score");
        requireNonNegative(awayScore, "Away score");
    }

    /**
     * Returns the sum of both scores. It is a {@code long}, so it cannot overflow.
     */
    public long totalScore() {
        return (long) homeScore + awayScore;
    }

    @Override
    public String toString() {
        return homeTeam + " " + homeScore + " - " + awayTeam + " " + awayScore;
    }

    private static String requireName(String team, String label) {
        if (team == null || team.isBlank()) {
            throw new IllegalArgumentException(label + " name must not be blank");
        }
        return team.strip();
    }

    private static void requireNonNegative(int score, String label) {
        if (score < 0) {
            throw new IllegalArgumentException(label + " must not be negative, was " + score);
        }
    }
}

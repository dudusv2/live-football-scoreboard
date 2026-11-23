package com.sportradar.scoreboard;

/**
 * Immutable snapshot of a match at the moment it was read from the {@link Scoreboard}.
 *
 * @param homeTeam  name of the home team
 * @param awayTeam  name of the away team
 * @param homeScore goals scored by the home team
 * @param awayScore goals scored by the away team
 */
public record Match(String homeTeam, String awayTeam, int homeScore, int awayScore) {

    public int totalScore() {
        return homeScore + awayScore;
    }

    @Override
    public String toString() {
        return homeTeam + " " + homeScore + " - " + awayTeam + " " + awayScore;
    }
}

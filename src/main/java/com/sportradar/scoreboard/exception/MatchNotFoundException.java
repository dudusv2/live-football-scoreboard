package com.sportradar.scoreboard.exception;

import java.io.Serial;

/**
 * Thrown when an operation refers to a match that is not in progress.
 */
public class MatchNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public MatchNotFoundException(String homeTeam, String awayTeam) {
        super("No match in progress between " + homeTeam + " and " + awayTeam);
    }
}

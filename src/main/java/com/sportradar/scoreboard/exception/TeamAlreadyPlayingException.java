package com.sportradar.scoreboard.exception;

import java.io.Serial;

/**
 * Thrown when starting a match for a team that is already playing another match in progress.
 */
public class TeamAlreadyPlayingException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public TeamAlreadyPlayingException(String team) {
        super(team + " is already playing a match in progress");
    }
}

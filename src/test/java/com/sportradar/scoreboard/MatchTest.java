package com.sportradar.scoreboard;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MatchTest {

    @Test
    void totalScoreIsSumOfBothTeams() {
        assertThat(new Match("Spain", "Brazil", 10, 2).totalScore()).isEqualTo(12);
    }

    @Test
    void formatsLikeScoreboardLine() {
        assertThat(new Match("Mexico", "Canada", 0, 5)).hasToString("Mexico 0 - Canada 5");
    }
}

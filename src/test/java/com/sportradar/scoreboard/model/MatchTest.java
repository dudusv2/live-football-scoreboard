package com.sportradar.scoreboard.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchTest {

    @Test
    void totalScoreIsSumOfBothTeams() {
        assertThat(new Match("Spain", "Brazil", 10, 2).totalScore()).isEqualTo(12);
    }

    @Test
    void formatsLikeScoreboardLine() {
        assertThat(new Match("Mexico", "Canada", 0, 5)).hasToString("Mexico 0 - Canada 5");
    }

    @Test
    void totalScoreDoesNotOverflow() {
        assertThat(new Match("Spain", "Brazil", Integer.MAX_VALUE, 1).totalScore())
                .isEqualTo(Integer.MAX_VALUE + 1L);
    }

    @Test
    void trimsTeamNames() {
        assertThat(new Match(" Spain ", "Brazil\t", 0, 0)).isEqualTo(new Match("Spain", "Brazil", 0, 0));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsBlankTeamNames(String blank) {
        assertThatThrownBy(() -> new Match(blank, "Brazil", 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Match("Spain", blank, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeScores() {
        assertThatThrownBy(() -> new Match("Spain", "Brazil", -1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Match("Spain", "Brazil", 0, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}

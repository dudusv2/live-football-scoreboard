package com.sportradar.scoreboard;

import com.sportradar.scoreboard.exception.MatchNotFoundException;
import com.sportradar.scoreboard.exception.TeamAlreadyPlayingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class ScoreboardConcurrencyTest {

    private static final int MATCHES = 200;
    private static final int UPDATES_PER_MATCH = 50;

    private final Scoreboard scoreboard = new Scoreboard();

    @Test
    void handlesConcurrentStartsAndUpdatesOfDifferentMatches() throws Exception {
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < MATCHES; i++) {
                String home = "Home " + i;
                String away = "Away " + i;
                results.add(executor.submit(() -> {
                    startSignal.await();
                    scoreboard.startMatch(home, away);
                    for (int goals = 1; goals <= UPDATES_PER_MATCH; goals++) {
                        scoreboard.updateScore(home, away, goals, 0);
                        scoreboard.getSummary();
                    }
                    return null;
                }));
            }
            startSignal.countDown();
            for (Future<?> result : results) {
                result.get();
            }
        }

        assertThat(scoreboard.getSummary())
                .hasSize(MATCHES)
                .allSatisfy(match -> assertThat(match.homeScore()).isEqualTo(UPDATES_PER_MATCH));
    }

    @Test
    void allowsOnlyOneOfConcurrentStartsForTheSameTeam() throws Exception {
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            IntStream.range(0, MATCHES).forEach(i -> results.add(executor.submit(() -> {
                startSignal.await();
                try {
                    scoreboard.startMatch("Mexico", "Opponent " + i);
                    return true;
                } catch (TeamAlreadyPlayingException e) {
                    return false;
                }
            })));
            startSignal.countDown();

            long started = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    started++;
                }
            }
            assertThat(started).isEqualTo(1);
        }

        assertThat(scoreboard.getSummary()).hasSize(1);
    }

    @Test
    void allowsOnlyOneOfConcurrentFinishesOfTheSameMatch() throws Exception {
        scoreboard.startMatch("Mexico", "Canada");
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            IntStream.range(0, 50).forEach(i -> results.add(executor.submit(() -> {
                startSignal.await();
                try {
                    scoreboard.finishMatch("Mexico", "Canada");
                    return true;
                } catch (MatchNotFoundException e) {
                    return false;
                }
            })));
            startSignal.countDown();

            long finished = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    finished++;
                }
            }
            assertThat(finished).isEqualTo(1);
        }

        assertThat(scoreboard.getSummary()).isEmpty();
    }
}

package com.sportradar.scoreboard;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * In-memory scoreboard of football matches in progress.
 *
 * <p>A match is identified by its home and away team names. Team names are trimmed and compared
 * case-sensitively. A team can play only one match in progress at a time.
 *
 * <p>All public methods are thread-safe.
 */
public final class Scoreboard {

    private static final Comparator<LiveMatch> SUMMARY_ORDER =
            Comparator.comparingInt((LiveMatch liveMatch) -> liveMatch.match().totalScore()).reversed()
                    .thenComparing(Comparator.comparingLong(LiveMatch::startOrder).reversed());

    private final Map<MatchKey, LiveMatch> matchesInProgress = new HashMap<>();
    private long nextStartOrder;

    /**
     * Starts a new match with an initial score of 0 - 0.
     *
     * @return the started match
     * @throws IllegalArgumentException    if a team name is blank or both names are the same
     * @throws TeamAlreadyPlayingException if either team is already playing a match in progress
     */
    public synchronized Match startMatch(String homeTeam, String awayTeam) {
        MatchKey key = MatchKey.of(homeTeam, awayTeam);
        requireNotPlaying(key.homeTeam());
        requireNotPlaying(key.awayTeam());

        Match match = new Match(key.homeTeam(), key.awayTeam(), 0, 0);
        matchesInProgress.put(key, new LiveMatch(match, nextStartOrder++));
        return match;
    }

    /**
     * Replaces the score of a match in progress with the given absolute values.
     *
     * <p>Lowering a score is allowed so that corrections (for example a disallowed goal) can be applied.
     *
     * @return the match with the updated score
     * @throws IllegalArgumentException if a team name is blank or a score is negative
     * @throws MatchNotFoundException   if the match is not in progress
     */
    public synchronized Match updateScore(String homeTeam, String awayTeam, int homeScore, int awayScore) {
        requireNonNegative(homeScore, "Home score");
        requireNonNegative(awayScore, "Away score");
        MatchKey key = MatchKey.of(homeTeam, awayTeam);
        LiveMatch current = findInProgress(key);

        Match updated = new Match(key.homeTeam(), key.awayTeam(), homeScore, awayScore);
        matchesInProgress.put(key, new LiveMatch(updated, current.startOrder()));
        return updated;
    }

    /**
     * Finishes a match in progress and removes it from the scoreboard.
     *
     * @return the match with its final score
     * @throws IllegalArgumentException if a team name is blank
     * @throws MatchNotFoundException   if the match is not in progress
     */
    public synchronized Match finishMatch(String homeTeam, String awayTeam) {
        MatchKey key = MatchKey.of(homeTeam, awayTeam);
        Match finished = findInProgress(key).match();
        matchesInProgress.remove(key);
        return finished;
    }

    /**
     * Returns the matches in progress ordered by total score, highest first. Matches with the same total
     * score are ordered by start time, most recently started first.
     *
     * @return an immutable snapshot of the matches in progress
     */
    public synchronized List<Match> getSummary() {
        return matchesInProgress.values().stream()
                .sorted(SUMMARY_ORDER)
                .map(LiveMatch::match)
                .toList();
    }

    /**
     * Finds the match in progress that the given team is playing, either at home or away.
     *
     * @return the match, or an empty {@code Optional} if the team is not playing right now
     * @throws IllegalArgumentException if the team name is blank
     */
    public synchronized Optional<Match> findMatchByTeam(String team) {
        String name = MatchKey.normalize(team, "Team");
        return matchesInProgress.entrySet().stream()
                .filter(entry -> entry.getKey().involves(name))
                .map(entry -> entry.getValue().match())
                .findFirst();
    }

    private LiveMatch findInProgress(MatchKey key) {
        LiveMatch liveMatch = matchesInProgress.get(key);
        if (liveMatch == null) {
            throw new MatchNotFoundException(key.homeTeam(), key.awayTeam());
        }
        return liveMatch;
    }

    private void requireNotPlaying(String team) {
        if (findMatchByTeam(team).isPresent()) {
            throw new TeamAlreadyPlayingException(team);
        }
    }

    private static void requireNonNegative(int score, String label) {
        if (score < 0) {
            throw new IllegalArgumentException(label + " must not be negative, was " + score);
        }
    }

    private record LiveMatch(Match match, long startOrder) {
    }

    private record MatchKey(String homeTeam, String awayTeam) {

        static MatchKey of(String homeTeam, String awayTeam) {
            String home = normalize(homeTeam, "Home team");
            String away = normalize(awayTeam, "Away team");
            if (home.equals(away)) {
                throw new IllegalArgumentException("A team cannot play against itself: " + home);
            }
            return new MatchKey(home, away);
        }

        boolean involves(String team) {
            return homeTeam.equals(team) || awayTeam.equals(team);
        }

        static String normalize(String team, String label) {
            if (team == null || team.isBlank()) {
                throw new IllegalArgumentException(label + " name must not be blank");
            }
            return team.strip();
        }
    }
}

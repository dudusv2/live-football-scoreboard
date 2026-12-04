# Live Football World Cup Scoreboard

A small Java library that keeps track of football matches in progress and shows a live summary.

## Requirements

- Java 21 (the build fails on older JDKs)
- Maven 3.9+

```bash
mvn verify
```

## Usage

```java
Scoreboard scoreboard = new Scoreboard();

scoreboard.startMatch("Mexico", "Canada");
scoreboard.updateScore("Mexico", "Canada", 0, 5);

List<Match> summary = scoreboard.getSummary();             // [Mexico 0 - Canada 5]
Optional<Match> canada = scoreboard.findMatchByTeam("Canada");

Match result = scoreboard.finishMatch("Mexico", "Canada"); // Mexico 0 - Canada 5
```

## API

| Operation | Method | Failure |
|---|---|---|
| Start a match (0 - 0) | `Match startMatch(home, away)` | `TeamAlreadyPlayingException`, `IllegalArgumentException` |
| Update the score | `Match updateScore(home, away, homeScore, awayScore)` | `MatchNotFoundException`, `IllegalArgumentException` |
| Finish a match | `Match finishMatch(home, away)` | `MatchNotFoundException`, `IllegalArgumentException` |
| Summary of matches in progress | `List<Match> getSummary()` | – |
| **Extra:** find a team's live match | `Optional<Match> findMatchByTeam(team)` | `IllegalArgumentException` |

`Match` is an immutable record: `homeTeam`, `awayTeam`, `homeScore`, `awayScore`, `totalScore()`. It validates
its arguments (non-blank names, non-negative scores) and `totalScore()` returns a `long`, so large scores
cannot overflow and break the ordering.

### Summary order

1. Total score, highest first.
2. If totals are equal, the most recently started match comes first.

## Assumptions

- **A match is identified by its home and away team names.** The caller passes both names to update or finish
  a match. The order matters: `updateScore("Canada", "Mexico", ...)` does not find the match `Mexico - Canada`.
- **A team plays at most one match in progress at a time.** Starting a match for a team that is already
  playing is rejected. This also prevents starting the same match twice.
- **Team names** must not be null or blank. Leading and trailing whitespace is removed. Names are compared
  case-sensitively. The library assumes callers use canonical names, for example from a reference list of teams.
- **Scores are absolute, not deltas.** `updateScore` sets the whole score, as the task describes
  ("Mexico 0 – Canada 5"). Absolute values are idempotent, so a repeated or retried update gives the same result.
- **Scores may go down.** Lowering a score allows corrections, for example a goal disallowed by VAR. Only
  negative scores are rejected.
- **Finished matches are removed.** `finishMatch` returns the final score so the caller can store it, but the
  scoreboard keeps no history. It only tracks matches in progress.
- **"Most recently started" means the order of `startMatch` calls,** not the time of the last score update.
  Updating a score does not change a match's position among matches with the same total.
- **Errors are reported with exceptions.** Invalid input causes `IllegalArgumentException`. A broken state
  rule causes a specific unchecked exception, so callers can handle "not found" and "already playing" separately.

## Reasoning and design

- **One entry point, `Scoreboard`,** with a small API, plus `model` (`Match`) and `exception` subpackages.
  The task asks for a simple library, so I did not add an interface or repository layer that has only one
  implementation. Extracting an interface later is a
  non-breaking change if a second implementation is needed.
- **Immutable `Match` snapshots.** Callers never get access to internal state. `getSummary()` returns an
  unmodifiable copy that later updates do not change.
- **Start order is a sequence number, not a timestamp.** Two matches can start within the same millisecond,
  and the system clock can move backwards. A counter is deterministic and needs no `Clock` in tests.
- **Storage:** a `HashMap` keyed by `(home, away)` gives O(1) update and finish. The summary is sorted
  when it is requested (O(n log n)).
- **Thread safety:** every public method is `synchronized`. A live feed may update several matches from
  different threads, and the "team already playing" check must be atomic with the insert. Contention is not
  a concern because only a few dozen matches run at once.
- **No dependencies** apart from JUnit 5 and AssertJ for tests.

## Trade-offs

| Decision | Benefit | Cost |
|---|---|---|
| Sort on each `getSummary()` call | Simple. Updates stay O(1). | O(n log n) per read. For the number of simultaneous World Cup matches this does not matter. A `TreeSet` ordered by score would make reads cheaper but needs a remove and re-insert on each update. |
| One lock (`synchronized`) | Correct and easy to review. Check-then-act steps are atomic. | Reads and writes are serialized. A `ReadWriteLock` or copy-on-write snapshot would help only with many readers, which is not a current need. |
| Linear scan for "team already playing" and `findMatchByTeam` | No second index to keep in sync. | O(n) over matches in progress. A team-to-match index would make it O(1) when n is large. |
| Matches identified by team names | Matches the task wording. No IDs to manage. | Callers must know the home/away order. A real feed would usually use a match ID. |
| Absolute scores | Idempotent, simple, supports corrections. | No goal history (scorer or minute). Goal events would be a separate model. |
| In-memory only | No infrastructure. | State is lost on restart. Persistence is out of scope for a library. |

## Extra feature: find the match a team is playing

```java
Optional<Match> findMatchByTeam(String team)
```

Returns the match in progress that the team is playing, at home or away, or `Optional.empty()` if the team
is not playing right now.

**Why this feature?**

- Clients often know only one team, for example a team page, a push notification for followed teams, or a
  search box. Without this method they would have to load the whole summary and filter it themselves.
- It follows from the assumption that a team plays at most one live match. Because of that, the result is
  unique and `Optional` is the right return type.
- `startMatch` uses the same lookup for its "team already playing" check, so the feature also removes
  duplicated logic.
- It is read-only, so it adds no new state and no new ways for the scoreboard to become inconsistent.

The feature is added in a separate commit: `Add finding the match in progress by team`.

## Project structure

```
src/main/java/com/sportradar/scoreboard/
  Scoreboard.java                   public API and in-memory state
  model/Match.java                  immutable, validated match snapshot
  exception/MatchNotFoundException.java
  exception/TeamAlreadyPlayingException.java
src/test/java/com/sportradar/scoreboard/
  ScoreboardTest.java               behaviour per operation, including the example scenario
  ScoreboardConcurrencyTest.java    concurrent starts, updates and finishes
  model/MatchTest.java              validation, total score, formatting
```

## Possible next steps

- A match ID in addition to team names, if the data feed provides one.
- Score change listeners, so a UI or notification service can react without polling.
- Case-insensitive team names, or a `Team` value type backed by a reference list.

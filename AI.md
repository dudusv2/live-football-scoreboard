# AI usage

## How I used AI

I used GitHub Copilot CLI for requirements analysis, design alternatives, code and test generation, and
documentation. The useful part was not just generating methods: it was exposing decisions that the
exercise leaves open and checking how those decisions affect the API, state consistency, and tests.

The implementation was AI-assisted, not just the documentation. I remain responsible for the submitted
solution and for explaining its behaviour and limitations. The sections below connect the AI discussion
to the code rather than treating every suggestion as something that had to be implemented.

## Context and prompt history

The context included the exercise specification, its expected summary ordering, and the requirement for
a simple Maven library with exactly one additional operation in a separate commit. The current source,
tests, and README were also inspected when preparing this document.

This is a condensed prompt history, not a verbatim transcript. The initial implementation entries come
from the project's recorded AI usage history.

| Stage | Request or direction | Outcome |
|---|---|---|
| Initial implementation | Build the Java project from the supplied exercise specification. | AI-assisted implementation, tests, and documentation. |
| Feature selection | Choose finding the active match involving a team as the additional operation. | `findMatchByTeam(String)` returns `Optional<Match>`. |
| Build environment | Keep dependency resolution local when a company Maven repository was contacted. | Local dependency resolution was used during that session. |
| Requirements analysis | Identify functional requirements, ambiguities, assumptions, edge cases, concurrency risks, and acceptance criteria before writing code. | Explicit consideration of duplicate fixtures, identity, score corrections, finished matches, ordering, and thread safety. |
| Design exploration | Propose a package structure and responsibility diagram, compare alternatives, and wait for approval rather than implement. | An alternative ID-based design was discussed; it is not the architecture of the submitted code. |
| Documentation | Base `AI.md` on the actual code and explain the reasoning behind AI-assisted work. | This document ties the discussion to the implementation and test suite. |

## Design decisions reflected in the code

### Match identity and duplicate fixtures

`Scoreboard` stores active matches in a `HashMap<MatchKey, LiveMatch>`. `MatchKey` contains the home and
away names, so their order matters. Names are stripped of surrounding whitespace and compared
case-sensitively; canonical team naming is the caller's responsibility.

The implementation assumes that a team can participate in only one active match. `startMatch` checks
both teams before inserting anything. This rejects duplicate fixtures and overlapping participation,
including the same fixture with the teams reversed.

AI also proposed opaque match IDs and allowing duplicate fixtures. That is a valid alternative, but the
current contract takes the simpler team-based approach. This is a documented assumption, not a rule
stated by the exercise.

### Score updates and lifecycle

Scores are absolute replacements, not increments. Downward corrections are allowed; negative scores
are not. `updateScore` constructs and validates a new immutable `Match` before replacing the stored
entry, preserving its original start order.

`finishMatch` returns the last snapshot and removes the entry. Updating or finishing an inactive fixture
throws `MatchNotFoundException`. There is no retained history or separate finished state.

### Deterministic ordering

`SUMMARY_ORDER` sorts by total score descending, then `LiveMatch.startOrder` descending. A sequence
number avoids timestamp collisions and clock adjustments. Score updates retain that number, so they
cannot make an older match appear newly started.

`Match.totalScore()` promotes an operand to `long` before addition. Returning a `long` alone would not
be enough if the addition had already overflowed as an `int`.

### Thread safety and snapshots

Every public `Scoreboard` operation is `synchronized` on the same instance. The lock covers the whole
operation, not just individual map accesses. In particular, checking that neither team is playing and
registering the match must happen atomically.

A `ConcurrentHashMap` alone would not protect that invariant. The single lock also prevents a summary
from mixing states across concurrent updates. Sorting happens while holding the lock: this favours a
simple consistency model over maximum read throughput.

Returned `Match` records are immutable. Updates replace them rather than mutate them, and
`getSummary()` returns an unmodifiable list. A previously returned summary therefore remains a snapshot.

### Keeping the library small

The code uses one concrete `Scoreboard`, a public `Match` record, two domain exceptions, and private
records for storage details. There is no repository layer, factory, or interface with only one
implementation. Those abstractions were considered during design exploration but are not necessary
for this in-memory library.

The additional operation, `findMatchByTeam`, follows naturally from the one-active-match-per-team
assumption. It adds no state or secondary index, and its lookup is reused by the start validation.
Its separate commit is `99e7004` (`Add finding the match in progress by team`).

## Tests and verification

The tests make the important decisions executable:

| Test area | Concrete checks in the suite |
|---|---|
| Required example | `ordersMatchesFromExampleScenario` asserts the exact supplied ordering. |
| Tie-breaking | Updating an older match or correcting its score back to a tie preserves start order. |
| Validation and lifecycle | Blank names, self-matches, duplicate starts, negative scores, swapped team order, and operations on missing matches. |
| Snapshot ownership | Later updates do not change an earlier summary; callers cannot clear the returned list. |
| Numeric safety | Totals beyond the `int` range are calculated and ranked correctly. |
| Concurrency | Concurrent starts and updates across 200 matches, competing starts for one team, and competing finishes for one match. |

The concurrency tests use a `CountDownLatch` to coordinate workers, inspect `Future` results so worker
failures are not lost, and have a test timeout. They exercise contention without depending on sleeps.
They are useful regression checks, not a formal proof of every possible thread interleaving.

The project verification command is `mvn verify`. This documentation update is based on source and test
inspection; it does not assert a fresh test run.

## Limitations worth making explicit

Team-based identity cannot distinguish an old fixture from a new fixture with the same home/away pair.
A delayed update could therefore affect the new fixture. Synchronization does not solve that problem,
nor does it detect out-of-order upstream score events. Match IDs and event versions would require a
different contract.

Team lookup and start validation scan active matches in O(n); summary generation is O(n log n).
Updates and finishes use average O(1) map access. The single lock serializes readers and writers.
These are deliberate simplicity trade-offs, not claims that the design suits an arbitrarily large feed.

## Artifacts

The exercise specification and its example provide the acceptance reference. The AI requirements
analysis and responsibility diagram capture the explored alternatives; they are not additional product
requirements. `README.md` documents the selected contract, while `Scoreboard.java`, `model/Match.java`,
`ScoreboardTest.java`, `ScoreboardConcurrencyTest.java`, and `model/MatchTest.java` show how that contract
is implemented and checked. Git history records the implementation steps and the separate feature commit.
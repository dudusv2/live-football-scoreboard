# AI usage

## Summary

The library was built with **GitHub Copilot CLI** (agent mode, model Claude Opus 5.5) in a terminal session.
I used it to:

- read the task description and turn it into a plan
- ask me about the decisions that needed my input (commit identity, choice of the extra feature)
- write the code, tests and documentation, one commit per step
- run `mvn verify` after every change

The agent proposed the design decisions. Each one is written down in the README, so I can review it and
explain why it was made.

## Prompt history

Prompts from me, in order:

1. > Create new program /Users/jakubduda/IdeaProjects/sportRadar according to requirments in txt file there

   The file was the task description ("Live Football World Cup Scoreboard" coding exercise).

2. The agent asked which git author to use and which extra feature to add. It suggested three options:
   - find the match in progress by team
   - a history of finished matches
   - score change listeners

   My answers: author `Jakub Duda <duduskuba@gmail.com>`, feature **find match by team**.

3. When the agent tried to contact the company Maven repository to check for dependencies:
   > For now make it local

   As a result, the build only uses libraries that were already in the local Maven cache (JUnit 5.12.2,
   AssertJ 3.25.3).

## How the agent worked (artifacts that guided the implementation)

The plan the agent followed, which I agreed with:

1. **Requirements analysis.** List the open questions in the task and decide on each one:
   - How is a match identified? By the home and away names.
   - Can a team play two matches at once? No.
   - Are scores absolute or deltas? Absolute, and they may go down for corrections.
   - What does "most recently started" mean? The order of `startMatch` calls, using a sequence number
     instead of a timestamp.
   - What happens to finished matches? They are removed, and `finishMatch` returns the final score.
   - Is the scoreboard thread-safe? Yes, using `synchronized`.
2. **Commit plan**, so a reviewer can follow the history:
   1. Set up the Maven project
   2. Start, update and finish
   3. Summary ordering, with the example from the task as a test
   4. Concurrency tests
   5. Extra feature, in its own commit as the task requires
   6. Documentation
3. **Verification.**
   - Run `mvn verify` after each step.
   - Check the concurrency tests by temporarily removing `synchronized`. Without it the tests failed, which
     shows they really check thread safety. The change was then reverted.
   - Remove duplicated logic: after the extra feature was added, `startMatch` reuses `findMatchByTeam` for its
     "team already playing" check.

## Checks covered by tests

- The example scenario from the task is a test (`ordersMatchesFromExampleScenario`) and produces the expected
  order.
- Ties are ordered by start order, not by the last update (`ordersTiesByStartTimeNotByLastScoreUpdate`).
- The public API is small, immutable, and documented with Javadoc.

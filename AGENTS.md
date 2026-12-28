# Conventions for the coding agent

These are here from the first change on. Rules that were added because of a mistake name the entry in `AGENT_LOG.md`.

- Read `ACCEPTANCE.md` first. Name the criteria that a change covers in the pull request.
- One change per pull request. CI has to pass, and a person reviews before the merge.
- Write the test for a criterion together with the code. The test's name holds the number, such as `b3_...`.
- Java 21, Spring Boot, plain JDBC through `JdbcClient`; no JPA, no Lombok. Records for data.
- Rules about data (one result per attempt, one retry per attempt) are also constraints in the database, not only checks in Java.
- The server never trusts the browser: it looks up the owner, the questions and the right choices itself.
- React with TypeScript in strict mode. No UI or state library.
- Don't add a dependency without a reason in the pull request.
- If something goes wrong (a failed test, a review finding, a wrong assumption), add it to `AGENT_LOG.md`: what, how it was caught, the fix, and the rule that would have prevented it.
- Errors are handled in one place for the whole application, and the tests also call addresses that don't exist. (Log 1)
- Before a test decides about somebody else's work, show that a correct solution passes it. (Log 4)

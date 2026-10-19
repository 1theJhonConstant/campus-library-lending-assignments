# Submission status, 19 October 2026 / 当前提交状态

## Implemented and checked

- Assignment 1 application-layer abstraction: `DataStore` interface, `AbstractLibraryStore` abstract class, and concrete JSON/Derby stores. The abstract class performs shared state validation through final methods and delegates persistence to abstract methods.
- Assignment 2 keeps the same campus library topic and adds five Swing tabs, embedded Apache Derby with three related tables, JDBC DAO reads and writes, a new member-contact update, and seven JUnit 4 tests. The original CUI and JSON mode remain available.
- JDK 21 `mvn clean verify` completed with 45 passing tests and a packaged executable JAR. A packaged-JAR Derby startup check succeeded. Five GUI tabs were rendered and visually checked in a native Swing window positioned outside the visible desktop.
- The local `.git` directory records distinct implementation commits with author `Codex assisted work`. The history begins with the observed Assignment 1 project on 19 October; it does not represent an earlier semester history or either student's own commits.

## Must be completed or checked before academic submission

- The Assignment 1 Word report was written before the abstract-class implementation. Update its design/class descriptions, diagrams, code excerpts and AI-use table to match the current code. Preserve the student's own edits and check the rendered pages. The earlier audit TXT is now partly outdated.
- The students must personally review and be able to explain the code, make and document their own substantial contributions to both design and implementation, write their individual reflections, enter the second member's real name and actual role, and sign only accurate declarations. No such work is inferred from the agent's commits.
- A shared GitHub repository URL and verifiable contributions from both students are not present. A local Git history alone does not fulfil the team GitHub evidence requirement.
- Record and submit the required demonstration video; `ASSIGNMENT2_VIDEO_GUIDE.md` is only a script. Check the course PDF for the final upload format and deadline.

The GUI screenshots in `screenshots/assignment2-gui/` are captures of a seeded running Swing application, not IntelliJ IDEA code screenshots. They can support the GUI evidence but must be captioned accurately.

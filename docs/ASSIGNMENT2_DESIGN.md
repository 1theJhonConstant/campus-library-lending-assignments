# Assignment 2 design and verification notes

## Scope and continuity

This is an extension of the same Campus Library Lending System used for Assignment 1. The member, copy and loan IDs, three-active-loan limit, fourteen-day loan period, return history and overdue rule are reused. The Assignment 1 CUI still uses an atomic JSON snapshot. Assignment 2 adds a Swing GUI, a persistent embedded Derby database, a new member-contact update, and database-focused JUnit 4 tests. The two stores are kept separate so launching the GUI cannot overwrite the earlier JSON file.

## Use cases and navigation

The librarian opens the five tabs: Overview, Members, Catalogue, Loans and Overdue. Members registers a reader or changes a contact. Catalogue adds and searches physical copies. Loans borrows, returns and views a member's history. Overdue lists active loans after their due date. A selected member, copy or loan fills the corresponding action field. Error messages leave the current screen open so the librarian can correct input; the window close button exits.

## Architecture

`Main` selects CUI/JSON or GUI/Derby from arguments and creates one `LibraryService`. `ConsoleUI` and `LibraryGui` are presentation classes. `LibraryService` holds business rules and validates candidate `LibraryState` snapshots. `DataStore` is the storage interface. `AbstractLibraryStore` is a real abstract base class: its final `load` and `save` methods run common validation and delegate storage-specific I/O to protected abstract methods. `JsonFileStore` and `DerbyLibraryStore` implement those methods. The Derby class is the DAO layer, with JDBC and schema setup kept out of the GUI and service. This uses interface polymorphism, inheritance, a Template Method in the abstract store and DAO separation in the Derby class.

```text
ConsoleUI ─┐
           ├── LibraryService ── DataStore
LibraryGui ┘                     ▲
                         AbstractLibraryStore
                          ▲              ▲
                    JsonFileStore   DerbyLibraryStore ── JDBC ── Derby Embedded
```

Derby tables: `MEMBERS`, `BOOK_COPIES`, `LOANS`. `LOANS` has foreign keys to both entity tables. The GUI uses SQL for member listing, escaped catalogue search, member history and overdue loans. Startup also reads all three tables to reconstruct and validate `LibraryState`. Mutations use distinct SQL paths for member insert, contact update, copy insert, loan insert and return-date update. `persistValidated` compares the candidate with the current database state, rejects removals or unsupported edits, and wraps the changes in a JDBC transaction. On failure it rolls back; `LibraryService` publishes the candidate only after `save` succeeds.

## Verification and limits

`mvn clean verify` compiles for JDK 21, runs the original tests and the seven new JUnit 4 database tests, then builds a single executable JAR. The JUnit 4 tests cover schema creation, restart recovery, contact update, SQL search escaping, member history and overdue boundary, transaction rollback and stale snapshot rejection. The 19 October build ran 45 tests with no failures, errors or skips. The console transcript is in `docs/assignment2-verification.log`.

`java -jar target/campus-library.jar --check-db --db=data/campus-library-db` checks that the packaged JAR can initialise or open Derby and query its counts without requiring a desktop display.

This remains a single local application. It has no login or fine calculation. Simultaneous editors of the same Derby database are not a supported workflow. Existing JSON files are not automatically imported. The GUI was visually inspected in a running, off-screen Swing window and its data paths were tested through the service and DAO. Native GUI captures with seeded demo data are in `docs/screenshots/assignment2-gui`; they are not IDEA editor screenshots. The student demonstration video remains to be recorded.

## AI assistance and real contribution record

Codex prepared the abstract store, Derby DAO, Swing GUI, tests, run configurations and this explanation in response to the user's October 19 request. The user supplied the existing project, JDK 21 constraint and goal. Git commits record the actual progression from the observed Assignment 1 baseline through these changes, authored as `Codex assisted work`; they are not evidence that either student wrote the code. Each student must review, test and make their own meaningful design and implementation contribution, then record only the work actually done. A shared GitHub repository and two students' commits are still required for a two-person submission.

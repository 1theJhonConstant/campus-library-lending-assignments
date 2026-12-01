# Campus Library Lending System

COMP603 / ENSE600 · Group P49 · Assignment 2

A Java application for a single library desk. The Swing interface stores readers,
physical book copies and loan history in Apache Derby Embedded.

## Build and run

From the directory containing `pom.xml`, with JDK 21 and Maven:

```text
mvn clean verify
java -jar target/campus-library.jar
```

The first build downloads Maven dependencies. The application creates its own
database in `data/campus-library-db` on first launch. It requires no DB server
or account credentials. The JAR and `Main.main()` start the Swing window by
default. Open `pom.xml` in IntelliJ IDEA with JDK 21 and use the
shared **Campus Library GUI** configuration for the same launch.

For fictional demo data, use:

```text
java -jar target/campus-library.jar --demo
```

This creates two readers and six copies in a separate Derby database. To repeat a
demo from a fresh state, choose a new path with `--db=data/demo-take-02`. Reuse the
same path to demonstrate persistence. The original Project 1 JSON workflow is
available explicitly through `--cui` and uses its own store.

## Work at the library desk

- The application opens a central main menu with five buttons stacked from top
  to bottom. Click a button to open its module in the same window. Each module
  has a **Back to menu** button. Navigation retains drafts and applied searches.
- **Overview** shows live counts. Select a count card to open its related module.
- **Members** registers a reader or updates their contact. Select a row and choose
  **Use selected member for loan** to carry that reader into Loans.
- **Catalogue** adds a physical copy and searches by ID, title or author. Select
  an available row and choose **Use selected copy for loan**.
- To remove an unused record, select its row and choose **Delete member** or
  **Delete copy**, then confirm the ID shown. Both active and returned loans
  protect linked records. Deleted IDs stay reserved.
- **Loans** borrows a copy by member ID and copy ID. A member may have three
  active loans, each due fourteen days after borrowing. Select an active loan to
  fill its return ID. A return makes the copy available and retains the record.
- **View history** applies a member filter. **Show all loans** resets it. A typed
  ID takes effect when you apply the filter. A rejected ID shows guidance beside
  the filter and preserves the current results. **Overdue** lists unreturned loans
  by due date, starting the day after they were due.

## Implementation and verification

- `Main` configures the store, service and desktop controller.
- `LibraryGui` is the Swing view. `LibraryDeskController` handles desk actions
  and the applied history filter. `LibraryService` owns lending rules.
- `DerbyLibraryStore` is the JDBC DAO. `AbstractLibraryStore` defines the
  validated load/save steps implemented by the Derby and JSON stores.
- `mvn clean verify` runs the JUnit 4 project tests and the retained JUnit 5
  tests. The packaged JAR also accepts `--check-db` for a headless startup check.

See [design notes](docs/ASSIGNMENT2_DESIGN.md) and the
[GUI redesign evidence](docs/GUI_REDESIGN.md) for the tested behaviors,
before/after captures and deployment scope.

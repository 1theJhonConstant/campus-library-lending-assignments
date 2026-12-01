# Assignment 2 design

The same member, physical-copy and loan model serves both the Project 1 JSON CUI
and the Project 2 Swing desk. Overview, Members, Catalogue, Loans and Overdue
are listed in a vertical column at the center of the main menu. The menu and
module pages use the same `CardLayout` in one window. A **Back to menu** button
returns to the menu without recreating the forms.

```text
Swing view -> Desk controller -> Library service -> DataStore
                       |                              |
                       +-------> Derby DAO <---------+
                                      |
                                 Embedded JDBC
```

The controller distinguishes a typed history ID from an applied filter and
routes commands to the service. The Catalogue view keeps its last successful
search so a write can refresh the results while preserving draft text. The
service prepares a validated immutable
state before persistence and publishes it only on success. In the DAO,
MEMBERS and BOOK_COPIES are parents of LOANS. Prepared JDBC statements query
member records, copy search, member loan history and overdue loans. The
database receives inserts for readers, copies and loans, plus updates for
contact and returned date. Primary and foreign keys maintain relationships.

`AbstractLibraryStore` defines the load/save template and delegates I/O to
its concrete stores. `DerbyLibraryStore.persistValidated` checks the expected
state and then applies changes inside one serializable transaction. A stale
request or failed write rolls back. Commit `1bdbc9d` fixes a defect in which
a stale borrow could replace a more recent contact on the same member ID.

The application is scoped to a single local desk. A second client can make
the first desk stale, in which case the app asks the operator to reopen.
There are no authentication, fines, reservations or automatic JSON imports.

Members and Catalogue can delete records with no active or returned loans.
Derby checks the expected state before writing and keeps its loan foreign keys.
Each successful deletion removes the record and writes its type and ID to
`RETIRED_IDS` in the same transaction. This stops future records from reusing
the deleted ID and stops an emptied demo database from recreating its seed rows.
The app creates the added table when it opens an earlier database.

The deletion build passed 55 tests, including 17 JUnit 4 cases. Six new cases
cover deletion persistence and ID reuse, active and returned loans, a stale
deletion request, demo reseeding, history filter reset and rollback. Desktop
checks also verified confirmation and cancellation, deletion in a sorted
table, filtered results and the refreshed Overview totals.

See [GUI redesign evidence](GUI_REDESIGN.md) for the latest desktop checks.
The file `assignment2-current-verification.txt` records the earlier Derby
regression and packaged build.

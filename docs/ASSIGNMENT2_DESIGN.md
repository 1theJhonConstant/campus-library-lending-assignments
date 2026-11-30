# Assignment 2 design

The same member, physical-copy and loan model serves both the Project 1 JSON CUI
and the Project 2 Swing desk. Overview, Members, Catalogue, Loans and Overdue
share a fixed left navigation in one Swing window. A `CardLayout` switches the
content area and retains the existing component instances.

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
See [GUI redesign evidence](GUI_REDESIGN.md) for the latest desktop checks.
The file `assignment2-current-verification.txt` records the earlier Derby
regression and packaged build.

# Assignment 2 design

The same member, physical-copy and loan model serves both the Project 1 JSON CUI
and the Project 2 Swing desk. The GUI connects users to common actions through
Overview, Members, Catalogue, Loans and Overdue tabs.

```text
Swing view -> Desk controller -> Library service -> DataStore
                       |                              |
                       +-------> Derby DAO <---------+
                                      |
                                 Embedded JDBC
```

The controller distinguishes a typed history ID from an applied filter and
routes commands to the service. The service prepares a validated immutable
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
The file `assignment2-current-verification.txt` records the latest tested
paths. Older dated artifacts in Git record earlier builds.

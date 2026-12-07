package cn.cjlu.library;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

import static org.junit.Assert.*;

/** Assignment 2 JDBC and business-rule tests deliberately use JUnit 4. */
public class DerbyLibraryStoreJUnit4Test {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private static final Clock TODAY = Clock.fixed(Instant.parse("2026-10-17T09:00:00Z"), ZoneOffset.UTC);

    private Path newDatabase(String name) { return temporary.getRoot().toPath().resolve(name); }

    @Test public void firstLaunchCreatesSchemaAndEmptyState() throws Exception {
        Path path = newDatabase("first");
        assertFalse(Files.exists(path));

        DerbyLibraryStore db = new DerbyLibraryStore(path);

        assertTrue(Files.isDirectory(path));
        assertEquals(LibraryState.empty(), db.load());
        assertTrue(db.listMembers().isEmpty());
        assertTrue(db.searchCopies("").isEmpty());
        assertTrue(db.overdueLoans(LocalDate.now(TODAY)).isEmpty());
        assertTrue(db.retiredIds("M").isEmpty());
    }

    @Test public void registrationCopyLoanAndReturnSurviveRestart() throws Exception {
        Path path = newDatabase("restart");
        LibraryService service = new LibraryService(new DerbyLibraryStore(path), TODAY);
        Member member = service.registerMember("Reader", "reader@example.com");
        BookCopy copy = service.addCopy("Java Basics", "Author");
        Loan loan = service.borrow(member.id(), copy.id());

        shutdownDatabase(path);
        LibraryService reloaded = new LibraryService(new DerbyLibraryStore(path), TODAY);
        assertEquals(service.snapshot(), reloaded.snapshot());
        assertFalse(reloaded.isAvailable(copy.id()));
        assertNull(reloaded.snapshot().loans().get(loan.id()).returnedOn());

        Loan returned = reloaded.returnLoan(loan.id());
        shutdownDatabase(path);
        DerbyLibraryStore reopened = new DerbyLibraryStore(path);
        LibraryService again = new LibraryService(reopened, TODAY);
        assertEquals(reloaded.snapshot(), again.snapshot());
        assertTrue(again.isAvailable(copy.id()));
        assertEquals(loan.id(), returned.id());
        assertEquals(LocalDate.now(TODAY), returned.returnedOn());
        assertEquals(List.of(returned), reopened.loansForMember(member.id()));
    }

    private static void shutdownDatabase(Path path) {
        String url = "jdbc:derby:" + path.toAbsolutePath().normalize().toString().replace('\\', '/');
        SQLException closed = assertThrows(SQLException.class,
                () -> DriverManager.getConnection(url + ";shutdown=true"));
        assertEquals("08006", closed.getSQLState());
    }

    @Test public void contactUpdateUsesSqlAndPersists() throws Exception {
        Path path = newDatabase("contact");
        LibraryService service = new LibraryService(new DerbyLibraryStore(path), TODAY);
        Member member = service.registerMember("Reader", "old@example.com");
        service.updateMemberContact(member.id(), "new@example.com");
        DerbyLibraryStore reopened = new DerbyLibraryStore(path);
        assertEquals("new@example.com", reopened.listMembers().getFirst().contact());
        assertEquals("new@example.com", reopened.load().members().get(member.id()).contact());
    }

    @Test public void sqlCatalogueSearchTreatsWildcardsAsText() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("search"));
        LibraryService service = new LibraryService(db, TODAY);
        service.addCopy("100% Java", "Ada");
        service.addCopy("Plain Java", "Bob");
        assertEquals(1, db.searchCopies("%").size());
        assertEquals("100% Java", db.searchCopies("%").getFirst().title());
        assertEquals(2, db.searchCopies("Java").size());
    }

    @Test public void databaseQueriesReturnHistoryAndDueDateBoundary() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("queries"));
        LibraryService service = new LibraryService(db, TODAY);
        Member member = service.registerMember("Reader", "reader@example.com");
        BookCopy copy = service.addCopy("Book", "Author");
        Loan loan = service.borrow(member.id(), copy.id());
        LocalDate dueDay = LocalDate.of(2026, 10, 31);
        LocalDate nextDay = LocalDate.of(2026, 11, 1);
        assertEquals(dueDay, loan.dueDate());
        assertEquals(List.of(loan), db.loansForMember(member.id()));
        assertTrue("An active loan on its due date is not overdue", db.overdueLoans(dueDay).isEmpty());
        assertEquals("The same active loan is overdue the next day", List.of(loan), db.overdueLoans(nextDay));

        Clock followingDay = Clock.fixed(nextDay.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        LibraryService nextDayService = new LibraryService(db, followingDay);
        Loan returned = nextDayService.returnLoan(loan.id());
        assertEquals(nextDay, returned.returnedOn());
        assertTrue(db.overdueLoans(nextDay).isEmpty());
        assertEquals(List.of(returned), db.loansForMember(member.id()));
    }

    @Test public void rejectedChangeRollsBackEarlierInserts() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("rollback"));
        LibraryService service = new LibraryService(db, TODAY);
        BookCopy copy = service.addCopy("Original", "Author");
        LibraryState candidate = service.snapshot()
                .withMember(new Member("M0001", "New reader", "reader@example.com"))
                .withCopy(new BookCopy(copy.id(), "Changed", "Author"));
        assertThrows(IOException.class, () -> db.save(candidate));
        assertTrue(db.listMembers().isEmpty());
        assertEquals("Original", db.searchCopies("").getFirst().title());
    }

    @Test public void staleServiceCannotOverwriteNewlyCommittedData() throws Exception {
        Path path = newDatabase("stale");
        LibraryService first = new LibraryService(new DerbyLibraryStore(path), TODAY);
        LibraryService stale = new LibraryService(new DerbyLibraryStore(path), TODAY);
        first.registerMember("First", "first@example.com");
        assertThrows(IOException.class, () -> stale.addCopy("Second", "Author"));
        assertTrue(stale.snapshot().copies().isEmpty());
        assertEquals(1, new DerbyLibraryStore(path).listMembers().size());
    }

    @Test public void staleBorrowDoesNotRevertAnExistingMembersContact() throws Exception {
        Path path = newDatabase("stale-contact");
        DerbyLibraryStore db = new DerbyLibraryStore(path);
        LibraryService current = new LibraryService(db, TODAY);
        Member member = current.registerMember("Reader", "old@example.com");
        BookCopy copy = current.addCopy("Java Basics", "Author");
        LibraryService stale = new LibraryService(new DerbyLibraryStore(path), TODAY);
        LibraryState staleSnapshot = stale.snapshot();
        assertEquals("old@example.com", staleSnapshot.members().get(member.id()).contact());

        current.updateMemberContact(member.id(), "new@example.com");
        LibraryState updated = db.load();
        assertEquals("new@example.com", updated.members().get(member.id()).contact());

        IOException rejected = assertThrows(IOException.class, () -> stale.borrow(member.id(), copy.id()));
        assertEquals("The library data has changed. Reopen the app before trying again.", rejected.getMessage());

        LibraryState persisted = new DerbyLibraryStore(path).load();
        assertEquals(updated, persisted);
        assertEquals("new@example.com", persisted.members().get(member.id()).contact());
        assertTrue(persisted.loans().isEmpty());
        assertFalse(persisted.hasActiveLoan(copy.id()));
        assertSame(staleSnapshot, stale.snapshot());
    }

    @Test public void secondBorrowOfSamePhysicalCopyIsRejected() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("same-copy"));
        LibraryService service = new LibraryService(db, TODAY);
        Member first = service.registerMember("First", "first@example.com");
        Member second = service.registerMember("Second", "second@example.com");
        BookCopy copy = service.addCopy("Java Basics", "Author");
        Loan original = service.borrow(first.id(), copy.id());

        assertThrows(IllegalArgumentException.class, () -> service.borrow(second.id(), copy.id()));
        assertEquals(List.of(original), db.loansForMember(first.id()));
        assertTrue(db.loansForMember(second.id()).isEmpty());
    }

    @Test public void fourthActiveLoanIsRejectedUntilOneIsReturned() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("member-limit"));
        LibraryService service = new LibraryService(db, TODAY);
        Member member = service.registerMember("Reader", "reader@example.com");
        BookCopy first = service.addCopy("Book One", "Author");
        Loan firstLoan = service.borrow(member.id(), first.id());
        service.borrow(member.id(), service.addCopy("Book Two", "Author").id());
        service.borrow(member.id(), service.addCopy("Book Three", "Author").id());
        BookCopy fourth = service.addCopy("Book Four", "Author");

        assertThrows(IllegalArgumentException.class, () -> service.borrow(member.id(), fourth.id()));
        assertEquals(3, db.load().activeCount(member.id()));
        service.returnLoan(firstLoan.id());
        service.borrow(member.id(), fourth.id());
        assertEquals(3, db.load().activeCount(member.id()));
        assertEquals(4, db.loansForMember(member.id()).size());
    }

    @Test public void invalidHistoryFilterLeavesAppliedMemberAndLaterWritesIntact() throws Exception {
        Path path = newDatabase("history-filter");
        DerbyLibraryStore db = new DerbyLibraryStore(path);
        LibraryService service = new LibraryService(db, TODAY);
        LibraryDeskController desk = new LibraryDeskController(service, db);
        Member first = desk.register("First", "first@example.com");
        Member second = desk.register("Second", "second@example.com");
        Loan firstLoan = desk.borrow(first.id(), desk.addCopy("First Book", "Author").id());
        assertTrue(desk.applyHistoryFilter(second.id()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> desk.applyHistoryFilter("bad id"));
        assertTrue(desk.history().isEmpty());

        Loan otherReaderLoan = desk.borrow(second.id(), desk.addCopy("Second Book", "Author").id());
        assertEquals(List.of(firstLoan), desk.applyHistoryFilter(first.id()));

        IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                () -> desk.applyHistoryFilter("M9999"));
        assertEquals("Member not found.", missing.getMessage());
        assertEquals(List.of(firstLoan), desk.history());

        Loan laterLoan = desk.borrow(first.id(), desk.addCopy("Third Book", "Author").id());
        assertEquals(List.of(firstLoan, laterLoan), desk.history());
        assertEquals(List.of(firstLoan, laterLoan), new DerbyLibraryStore(path).loansForMember(first.id()));
        assertEquals(List.of(firstLoan, otherReaderLoan, laterLoan), desk.applyHistoryFilter(""));
    }

    @Test public void deletedRecordsStayAbsentAndIdsAreNotReusedAfterReopening() throws Exception {
        Path path = newDatabase("delete");
        DerbyLibraryStore db = new DerbyLibraryStore(path);
        LibraryService service = new LibraryService(db, TODAY);
        Member removedMember = service.registerMember("Unused reader", "reader@example.com");
        BookCopy preservedCopy = service.addCopy("Shared title", "Writer");
        BookCopy removedCopy = service.addCopy("Shared title", "Writer");

        service.deleteMember(removedMember.id());
        service.deleteCopy(removedCopy.id());
        assertTrue(service.snapshot().members().isEmpty());
        assertEquals(List.of(preservedCopy), service.search("Shared title"));

        shutdownDatabase(path);
        DerbyLibraryStore reopened = new DerbyLibraryStore(path);
        assertTrue(reopened.listMembers().isEmpty());
        assertEquals(List.of(preservedCopy), reopened.searchCopies("Shared title"));
        assertEquals(Set.of(removedMember.id()), reopened.retiredIds("M"));
        assertEquals(Set.of(removedCopy.id()), reopened.retiredIds("B"));

        LibraryService fresh = new LibraryService(reopened, TODAY);
        Member replacement = fresh.registerMember("Another reader", "other@example.com");
        BookCopy replacementCopy = fresh.addCopy("New title", "Writer");
        assertNotEquals(removedMember.id(), replacement.id());
        assertNotEquals(removedCopy.id(), replacementCopy.id());
        assertEquals(Set.of(removedMember.id()), reopened.retiredIds("M"));
        assertEquals(Set.of(removedCopy.id()), reopened.retiredIds("B"));
    }

    @Test public void activeAndReturnedLoansBothProtectTheirMemberAndCopy() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("protect-loans"));
        LibraryService service = new LibraryService(db, TODAY);
        Member member = service.registerMember("Reader", "reader@example.com");
        BookCopy copy = service.addCopy("Book", "Writer");
        Loan loan = service.borrow(member.id(), copy.id());
        LibraryState whileActive = service.snapshot();

        assertThrows(IllegalArgumentException.class, () -> service.deleteMember(member.id()));
        assertThrows(IllegalArgumentException.class, () -> service.deleteCopy(copy.id()));
        assertEquals(whileActive, db.load());

        Loan returned = service.returnLoan(loan.id());
        assertTrue(service.isAvailable(copy.id()));
        LibraryState afterReturn = service.snapshot();
        assertThrows(IllegalArgumentException.class, () -> service.deleteMember(member.id()));
        assertThrows(IllegalArgumentException.class, () -> service.deleteCopy(copy.id()));

        assertEquals(afterReturn, db.load());
        assertEquals(List.of(returned), db.loansForMember(member.id()));
        assertTrue(db.retiredIds("M").isEmpty());
        assertTrue(db.retiredIds("B").isEmpty());
    }

    @Test public void staleDeletionCannotRemoveARecordThatWasJustBorrowed() throws Exception {
        Path path = newDatabase("stale-delete");
        DerbyLibraryStore db = new DerbyLibraryStore(path);
        LibraryService current = new LibraryService(db, TODAY);
        Member member = current.registerMember("Reader", "reader@example.com");
        BookCopy copy = current.addCopy("Book", "Writer");
        LibraryService stale = new LibraryService(new DerbyLibraryStore(path), TODAY);
        Loan loan = current.borrow(member.id(), copy.id());

        assertThrows(IOException.class, () -> stale.deleteCopy(copy.id()));
        assertEquals(List.of(loan), db.loansForMember(member.id()));
        assertEquals(List.of(copy), db.searchCopies(""));
        assertTrue(db.retiredIds("B").isEmpty());
    }

    @Test public void clearedDemoDatabaseDoesNotRestoreDeletedRecords() throws Exception {
        Path path = newDatabase("empty-demo");
        String[] args = {"--check-db", "--demo", "--db=" + path};
        assertEquals(0, Main.run(args, new Scanner(""), new PrintWriter(new StringWriter())));
        DerbyLibraryStore db = new DerbyLibraryStore(path);
        LibraryService service = new LibraryService(db, TODAY);
        assertFalse(db.listMembers().isEmpty());
        for (Member member : db.listMembers()) {
            service.deleteMember(member.id());
        }
        for (BookCopy copy : db.searchCopies("")) {
            service.deleteCopy(copy.id());
        }

        assertEquals(0, Main.run(args, new Scanner(""), new PrintWriter(new StringWriter())));
        assertEquals(LibraryState.empty(), db.load());
    }

    @Test public void deletingTheFilteredMemberReturnsToAllLoanHistory() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("delete-filtered"));
        LibraryDeskController desk = new LibraryDeskController(new LibraryService(db, TODAY), db);
        Member borrower = desk.register("Borrower", "reader@example.com");
        Loan loan = desk.borrow(borrower.id(), desk.addCopy("Book", "Writer").id());
        Member unused = desk.register("Unused", "unused@example.com");
        assertEquals(List.of(), desk.applyHistoryFilter(unused.id()));

        assertTrue(desk.deleteMember(unused.id()));
        assertEquals(List.of(loan), desk.history());
    }

    @Test public void failedWriteRollsBackDeletionAndIdReservationTogether() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("rollback-delete"));
        LibraryService service = new LibraryService(db, TODAY);
        Member member = service.registerMember("Reader", "reader@example.com");
        BookCopy copy = service.addCopy("Original", "Writer");
        LibraryState original = service.snapshot();
        LibraryState invalidChange = original.withoutMember(member.id())
                .withCopy(new BookCopy(copy.id(), "Changed", "Writer"));

        assertThrows(IOException.class, () -> db.save(original, invalidChange));
        assertEquals(original, db.load());
        assertTrue(db.retiredIds("M").isEmpty());
    }
}

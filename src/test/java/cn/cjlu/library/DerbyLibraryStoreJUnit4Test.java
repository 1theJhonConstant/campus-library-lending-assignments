package cn.cjlu.library;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.Assert.*;

/** Assignment 2 JDBC and business-rule tests deliberately use JUnit 4. */
public class DerbyLibraryStoreJUnit4Test {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private static final Clock TODAY = Clock.fixed(Instant.parse("2026-10-17T09:00:00Z"), ZoneOffset.UTC);

    private Path newDatabase(String name) { return temporary.getRoot().toPath().resolve(name); }

    @Test public void firstLaunchCreatesSchemaAndEmptyState() throws Exception {
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("first"));
        assertEquals(LibraryState.empty(), db.load());
        assertTrue(db.listMembers().isEmpty());
        assertTrue(db.searchCopies("").isEmpty());
    }

    @Test public void registrationCopyLoanAndReturnSurviveRestart() throws Exception {
        Path path = newDatabase("restart");
        LibraryService service = new LibraryService(new DerbyLibraryStore(path), TODAY);
        Member member = service.registerMember("Reader", "reader@example.com");
        BookCopy copy = service.addCopy("Java Basics", "Author");
        Loan loan = service.borrow(member.id(), copy.id());
        LibraryService reloaded = new LibraryService(new DerbyLibraryStore(path), TODAY);
        assertEquals(service.snapshot(), reloaded.snapshot());
        assertFalse(reloaded.isAvailable(copy.id()));
        reloaded.returnLoan(loan.id());
        LibraryService again = new LibraryService(new DerbyLibraryStore(path), TODAY);
        assertTrue(again.isAvailable(copy.id()));
        assertNotNull(again.snapshot().loans().get(loan.id()).returnedOn());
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
        assertEquals(1, db.loansForMember(member.id()).size());
        assertTrue(db.overdueLoans(loan.dueDate()).isEmpty());
        assertEquals(loan.id(), db.overdueLoans(loan.dueDate().plusDays(1)).getFirst().id());
        service.returnLoan(loan.id());
        assertTrue(db.overdueLoans(loan.dueDate().plusDays(1)).isEmpty());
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
        current.updateMemberContact(member.id(), "new@example.com");

        assertThrows(IOException.class, () -> stale.borrow(member.id(), copy.id()));
        LibraryState persisted = db.load();
        assertEquals("new@example.com", persisted.members().get(member.id()).contact());
        assertTrue(persisted.loans().isEmpty());
        assertTrue(stale.snapshot().loans().isEmpty());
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
        DerbyLibraryStore db = new DerbyLibraryStore(newDatabase("history-filter"));
        LibraryService service = new LibraryService(db, TODAY);
        LibraryDeskController desk = new LibraryDeskController(service, db);
        Member first = desk.register("First", "first@example.com");
        Member second = desk.register("Second", "second@example.com");
        Loan firstLoan = desk.borrow(first.id(), desk.addCopy("First Book", "Author").id());
        assertEquals(List.of(firstLoan), desk.applyHistoryFilter(first.id()));
        assertTrue(desk.applyHistoryFilter(second.id()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> desk.applyHistoryFilter("M9999"));
        assertThrows(IllegalArgumentException.class, () -> desk.applyHistoryFilter("bad id"));
        assertTrue(desk.history().isEmpty());

        Loan secondLoan = desk.borrow(second.id(), desk.addCopy("Second Book", "Author").id());
        assertEquals(List.of(secondLoan), desk.history());
        assertEquals(List.of(firstLoan, secondLoan), desk.applyHistoryFilter(""));
    }
}

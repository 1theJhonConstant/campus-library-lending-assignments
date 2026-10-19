package cn.cjlu.library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class LibraryServiceTest {
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T04:00:00Z"), ZoneOffset.UTC);
    private MemoryStore store;
    private LibraryService service;
    private Member member;
    private BookCopy book;

    @BeforeEach
    void setUp() throws IOException {
        store = new MemoryStore();
        service = new LibraryService(store, CLOCK);
        member = service.registerMember(" Reader A ", "reader@example.com");
        book = service.addCopy("Java Basics", "Demo Author");
    }

    @Test
    void registrationTrimsInputAndAssignsUniqueIds() throws IOException {
        Member second = service.registerMember("Reader A", "reader@example.com");
        assertEquals("Reader A", member.name());
        assertNotEquals(member.id(), second.id());
        assertEquals(2, service.snapshot().members().size());
    }

    @Test
    void blankFieldsDoNotChangeState() {
        LibraryState before = service.snapshot();
        assertThrows(IllegalArgumentException.class, () -> service.registerMember(" ", "a"));
        assertThrows(IllegalArgumentException.class, () -> service.addCopy("Title", ""));
        assertSame(before, service.snapshot());
    }

    @Test
    void differentPhysicalCopiesMayShareTheSameTitle() throws IOException {
        BookCopy second = service.addCopy(book.title(), book.author());
        assertNotEquals(book.id(), second.id());
        assertEquals(2, service.search("java").size());
    }

    @Test
    void searchMatchesTitleAuthorAndIdWithoutLocaleDependence() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals(1, service.search("JAVA").size());
            assertEquals(1, service.search("demo").size());
            assertEquals(1, service.search(book.id()).size());
            assertEquals(1, service.search("").size());
            assertTrue(service.search("not present").isEmpty());
        } finally { Locale.setDefault(previous); }
    }

    @Test
    void borrowSetsFourteenDayDueDateAndMakesCopyUnavailable() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        assertEquals(LocalDate.of(2026, 10, 17), loan.borrowedOn());
        assertEquals(LocalDate.of(2026, 10, 31), loan.dueDate());
        assertFalse(service.isAvailable(book.id()));
        assertEquals(1, service.loansFor(member.id()).size());
    }

    @Test
    void secondActiveLoanForOneCopyIsRejected() throws IOException {
        service.borrow(member.id(), book.id());
        Member other = service.registerMember("Other", "other@example.com");
        assertThrows(IllegalArgumentException.class, () -> service.borrow(other.id(), book.id()));
        assertEquals(1, service.snapshot().loans().size());
    }

    @Test
    void fourthActiveLoanIsRejectedButThreeAreAllowed() throws IOException {
        service.borrow(member.id(), book.id());
        for (int i = 0; i < 2; i++) {
            BookCopy extra = service.addCopy("Extra " + i, "Author");
            service.borrow(member.id(), extra.id());
        }
        BookCopy fourth = service.addCopy("Fourth", "Author");
        assertThrows(IllegalArgumentException.class, () -> service.borrow(member.id(), fourth.id()));
        assertEquals(3, service.snapshot().activeCount(member.id()));
        assertTrue(service.isAvailable(fourth.id()));
    }

    @Test
    void unknownMemberAndCopyAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.borrow("M9999", book.id()));
        assertThrows(IllegalArgumentException.class, () -> service.borrow(member.id(), "B9999"));
        assertThrows(IllegalArgumentException.class, () -> service.loansFor("M9999"));
        assertTrue(service.snapshot().loans().isEmpty());
    }

    @Test
    void returnKeepsHistoryAndAllowsNewLoan() throws IOException {
        Loan first = service.borrow(member.id(), book.id());
        Loan returned = service.returnLoan(first.id());
        assertEquals(LocalDate.of(2026, 10, 17), returned.returnedOn());
        assertTrue(service.isAvailable(book.id()));
        Loan second = service.borrow(member.id(), book.id());
        assertNotEquals(first.id(), second.id());
        assertEquals(2, service.loansFor(member.id()).size());
        assertEquals(1, service.snapshot().activeCount(member.id()));
    }

    @Test
    void duplicateAndUnknownReturnsAreRejected() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        service.returnLoan(loan.id());
        assertThrows(IllegalArgumentException.class, () -> service.returnLoan(loan.id()));
        assertThrows(IllegalArgumentException.class, () -> service.returnLoan("L9999"));
        assertEquals(1, service.snapshot().loans().size());
    }

    @Test
    void overdueStartsTheDayAfterTheDueDateAndExcludesReturnedLoans() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        assertTrue(new LibraryService(store, clockOn("2026-10-31")).overdueLoans().isEmpty());
        LibraryService later = new LibraryService(store, clockOn("2026-11-01"));
        assertEquals(1, later.overdueLoans().size());
        later.returnLoan(loan.id());
        assertTrue(later.overdueLoans().isEmpty());
    }

    @Test
    void saveFailureDoesNotPublishCandidateOrConsumeAnId() throws IOException {
        LibraryState before = service.snapshot();
        store.fail = true;
        assertThrows(IOException.class, () -> service.borrow(member.id(), book.id()));
        assertSame(before, service.snapshot());
        assertSame(before, store.state);
        assertTrue(service.isAvailable(book.id()));
        store.fail = false;
        assertEquals("L0001", service.borrow(member.id(), book.id()).id());
    }

    @Test
    void failedReturnKeepsLoanActive() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        store.fail = true;
        assertThrows(IOException.class, () -> service.returnLoan(loan.id()));
        assertTrue(service.loansFor(member.id()).getFirst().isActive());
        assertFalse(service.isAvailable(book.id()));
    }

    @Test
    void overdueListIsSortedByDueDateRatherThanInsertionOrder() throws IOException {
        Loan later = service.borrow(member.id(), book.id());
        BookCopy other = service.addCopy("Earlier book", "Author");
        LibraryService earlier = new LibraryService(store, clockOn("2026-10-15"));
        Loan firstDue = earlier.borrow(member.id(), other.id());
        LibraryService afterBoth = new LibraryService(store, clockOn("2026-11-01"));
        assertEquals(java.util.List.of(firstDue, later), afterBoth.overdueLoans());
    }

    @Test
    void stateAndRecordsCannotBeChangedThroughReturnedViews() {
        assertThrows(UnsupportedOperationException.class, () -> service.snapshot().members().clear());
        assertThrows(UnsupportedOperationException.class, () -> service.search("").clear());
    }

    @Test
    void backwardClockDoesNotCreateAnInvalidReturn() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        LibraryService earlier = new LibraryService(store, clockOn("2026-10-16"));
        assertThrows(IllegalArgumentException.class, () -> earlier.returnLoan(loan.id()));
        assertTrue(earlier.loansFor(member.id()).getFirst().isActive());
    }

    private static Clock clockOn(String date) {
        return Clock.fixed(LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    static class MemoryStore implements DataStore {
        LibraryState state = LibraryState.empty();
        boolean fail;
        public LibraryState load() { return state; }
        public void save(LibraryState next) throws IOException {
            if (fail) throw new IOException("Simulated disk failure");
            state = next;
        }
    }
}

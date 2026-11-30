package cn.cjlu.library;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class LibraryService {
    public static final int MAX_ACTIVE_LOANS = 3;
    public static final int LOAN_DAYS = 14;
    private LibraryState state;
    private final DataStore store;
    private final Clock clock;

    public LibraryService(DataStore store, Clock clock) throws IOException {
        this.store = Objects.requireNonNull(store);
        this.clock = Objects.requireNonNull(clock);
        state = Objects.requireNonNull(store.load());
        state.validate();
    }

    public Member registerMember(String name, String contact) throws IOException {
        Member member = new Member(nextId("M", state.members().keySet(), store.retiredIds("M")), name, contact);
        commit(state.withMember(member));
        return member;
    }

    public Member updateMemberContact(String memberId, String contact) throws IOException {
        Member existing = requireMember(memberId);
        Member updated = new Member(existing.id(), existing.name(), contact);
        commit(state.withMember(updated));
        return updated;
    }

    public BookCopy addCopy(String title, String author) throws IOException {
        BookCopy copy = new BookCopy(nextId("B", state.copies().keySet(), store.retiredIds("B")), title, author);
        commit(state.withCopy(copy));
        return copy;
    }

    Member memberForDeletion(String memberId) {
        Member member = requireMember(memberId);
        if (state.loans().values().stream().anyMatch(loan -> loan.memberId().equals(member.id()))) {
            throw new IllegalArgumentException("This member has loan history and cannot be deleted.");
        }
        return member;
    }

    BookCopy copyForDeletion(String copyId) {
        BookCopy copy = requireCopy(copyId);
        if (state.loans().values().stream().anyMatch(loan -> loan.copyId().equals(copy.id()))) {
            throw new IllegalArgumentException("This copy has loan history and cannot be deleted.");
        }
        return copy;
    }

    void deleteMember(String memberId) throws IOException {
        Member member = memberForDeletion(memberId);
        commit(state.withoutMember(member.id()));
    }

    void deleteCopy(String copyId) throws IOException {
        BookCopy copy = copyForDeletion(copyId);
        commit(state.withoutCopy(copy.id()));
    }

    public List<BookCopy> search(String query) {
        String term = Objects.requireNonNull(query).strip().toLowerCase(Locale.ROOT);
        return state.copies().values().stream().filter(c ->
                c.id().toLowerCase(Locale.ROOT).contains(term)
                || c.title().toLowerCase(Locale.ROOT).contains(term)
                || c.author().toLowerCase(Locale.ROOT).contains(term)).toList();
    }

    public Loan borrow(String memberId, String copyId) throws IOException {
        Member member = requireMember(memberId);
        BookCopy copy = requireCopy(copyId);
        if (state.hasActiveLoan(copy.id())) {
            throw new IllegalArgumentException("This copy is already on loan.");
        }
        if (state.activeCount(member.id()) >= MAX_ACTIVE_LOANS) {
            throw new IllegalArgumentException("Maximum of 3 active loans reached.");
        }
        LocalDate today = LocalDate.now(clock);
        Loan loan = new Loan(nextId("L", state.loans().keySet(), Set.of()), member.id(), copy.id(), today,
                today.plusDays(LOAN_DAYS), null);
        commit(state.withLoan(loan));
        return loan;
    }

    public Loan returnLoan(String loanId) throws IOException {
        Loan existing = state.loans().get(Inputs.id(loanId));
        if (existing == null) throw new IllegalArgumentException("Loan not found.");
        Loan returned = existing.returned(LocalDate.now(clock));
        commit(state.withLoan(returned));
        return returned;
    }

    public List<Loan> loansFor(String memberId) {
        Member member = requireMember(memberId);
        return state.loans().values().stream().filter(l -> l.memberId().equals(member.id())).toList();
    }

    public List<Loan> overdueLoans() {
        LocalDate today = LocalDate.now(clock);
        return state.loans().values().stream().filter(l -> l.isOverdue(today))
                .sorted(Comparator.comparing(Loan::dueDate).thenComparing(Loan::id)).toList();
    }

    public boolean isAvailable(String copyId) { return !state.hasActiveLoan(requireCopy(copyId).id()); }
    public LibraryState snapshot() { return state; }
    public LocalDate today() { return LocalDate.now(clock); }

    private Member requireMember(String id) {
        Member member = state.members().get(Inputs.id(id));
        if (member == null) throw new IllegalArgumentException("Member not found.");
        return member;
    }

    private BookCopy requireCopy(String id) {
        BookCopy copy = state.copies().get(Inputs.id(id));
        if (copy == null) throw new IllegalArgumentException("Book copy not found.");
        return copy;
    }

    private void commit(LibraryState candidate) throws IOException {
        candidate.validate();
        store.save(state, candidate);
        state = candidate;
    }

    private static String nextId(String prefix, Set<String> existing, Set<String> retired) {
        int number = existing.size() + 1;
        String id;
        do {
            id = prefix + String.format(Locale.ROOT, "%04d", number++);
        } while (existing.contains(id) || retired.contains(id));
        return id;
    }
}

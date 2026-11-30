package cn.cjlu.library;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Coordinates desk actions and keeps the last successfully applied history filter. */
final class LibraryDeskController {
    private final LibraryService service;
    private final DerbyLibraryStore store;
    private String historyMember = "";

    LibraryDeskController(LibraryService service, DerbyLibraryStore store) {
        this.service = service;
        this.store = store;
    }

    Member register(String name, String contact) throws IOException {
        return service.registerMember(name, contact);
    }

    void updateContact(String memberId, String contact) throws IOException {
        service.updateMemberContact(memberId, contact);
    }

    BookCopy addCopy(String title, String author) throws IOException {
        return service.addCopy(title, author);
    }

    Member memberForDeletion(String memberId) {
        return service.memberForDeletion(memberId);
    }

    BookCopy copyForDeletion(String copyId) {
        return service.copyForDeletion(copyId);
    }

    boolean deleteMember(String memberId) throws IOException {
        service.deleteMember(memberId);
        if (historyMember.equals(memberId)) {
            historyMember = "";
            return true;
        }
        return false;
    }

    void deleteCopy(String copyId) throws IOException {
        service.deleteCopy(copyId);
    }

    Loan borrow(String memberId, String copyId) throws IOException {
        return service.borrow(memberId, copyId);
    }

    Loan returnLoan(String loanId) throws IOException {
        return service.returnLoan(loanId);
    }

    List<Loan> applyHistoryFilter(String enteredId) throws IOException {
        String memberId = enteredId.isBlank() ? "" : Inputs.id(enteredId);
        if (!memberId.isEmpty() && !snapshot().members().containsKey(memberId)) {
            throw new IllegalArgumentException("Member not found.");
        }
        List<Loan> result = history(memberId);
        historyMember = memberId;
        return result;
    }

    List<Loan> history() throws IOException {
        return history(historyMember);
    }

    private List<Loan> history(String memberId) throws IOException {
        return memberId.isEmpty() ? List.copyOf(snapshot().loans().values()) : store.loansForMember(memberId);
    }

    List<Member> members() throws IOException {
        return store.listMembers();
    }

    List<BookCopy> copies(String term) throws IOException {
        return store.searchCopies(term);
    }

    List<Loan> overdueLoans() throws IOException {
        return store.overdueLoans(today());
    }

    LibraryState snapshot() {
        return service.snapshot();
    }

    LocalDate today() {
        return service.today();
    }
}

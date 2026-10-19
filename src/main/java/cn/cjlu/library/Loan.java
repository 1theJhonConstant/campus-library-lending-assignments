package cn.cjlu.library;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDate;
import java.util.Objects;

public record Loan(String id, String memberId, String copyId, LocalDate borrowedOn,
                   LocalDate dueDate, LocalDate returnedOn) {
    public Loan {
        id = Inputs.id(id);
        memberId = Inputs.id(memberId);
        copyId = Inputs.id(copyId);
        Objects.requireNonNull(borrowedOn, "borrowedOn");
        Objects.requireNonNull(dueDate, "dueDate");
        if (!dueDate.equals(borrowedOn.plusDays(LibraryService.LOAN_DAYS))) {
            throw new IllegalArgumentException("Loan period must be 14 days.");
        }
        if (returnedOn != null && returnedOn.isBefore(borrowedOn)) {
            throw new IllegalArgumentException("Return precedes borrowing.");
        }
    }

    @JsonIgnore
    public boolean isActive() { return returnedOn == null; }

    public boolean isOverdue(LocalDate today) {
        return isActive() && today.isAfter(dueDate);
    }

    public Loan returned(LocalDate today) {
        if (!isActive()) throw new IllegalArgumentException("Loan already returned.");
        return new Loan(id, memberId, copyId, borrowedOn, dueDate, today);
    }
}

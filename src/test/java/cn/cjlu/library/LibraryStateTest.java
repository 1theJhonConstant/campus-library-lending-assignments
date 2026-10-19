package cn.cjlu.library;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class LibraryStateTest {
    private final Member member = new Member("M1", "Reader", "contact");
    private final BookCopy copy = new BookCopy("B1", "Book", "Author");

    @Test
    void mapKeysMustMatchRecordIds() {
        LibraryState state = new LibraryState(1, Map.of("M2", member), Map.of(), Map.of());
        assertThrows(IllegalArgumentException.class, state::validate);
    }

    @Test
    void duplicateActiveCopyIsRejectedInASnapshot() {
        LibraryState state = LibraryState.empty().withMember(member).withCopy(copy)
                .withLoan(loan("L1", "B1")).withLoan(loan("L2", "B1"));
        assertThrows(IllegalArgumentException.class, state::validate);
    }

    @Test
    void snapshotCannotBypassThreeLoanLimit() {
        LibraryState state = LibraryState.empty().withMember(member);
        for (int i = 1; i <= 4; i++) {
            state = state.withCopy(new BookCopy("B" + i, "Book", "Author"))
                    .withLoan(loan("L" + i, "B" + i));
        }
        assertThrows(IllegalArgumentException.class, state::validate);
    }

    @Test
    void invalidDatesAndControlCharactersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Member("M1", "bad\nname", "contact"));
        assertThrows(IllegalArgumentException.class, () -> new BookCopy("bad id", "Book", "Author"));
        assertThrows(IllegalArgumentException.class, () -> new Loan("L1", "M1", "B1",
                LocalDate.of(2026, 10, 17), LocalDate.of(2026, 10, 30), null));
    }

    private Loan loan(String id, String copyId) {
        return new Loan(id, "M1", copyId, LocalDate.of(2026, 10, 17), LocalDate.of(2026, 10, 31), null);
    }
}

package cn.cjlu.library;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Immutable snapshot; an operation prepares a replacement before changing live state. */
public record LibraryState(int schemaVersion, Map<String, Member> members,
                           Map<String, BookCopy> copies, Map<String, Loan> loans) {
    public LibraryState {
        members = immutable(members);
        copies = immutable(copies);
        loans = immutable(loans);
    }

    private static <T> Map<String, T> immutable(Map<String, T> values) {
        Objects.requireNonNull(values, "Missing snapshot collection");
        values.forEach((key, value) -> {
            Inputs.id(key);
            Objects.requireNonNull(value, "Null snapshot record");
        });
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static LibraryState empty() {
        return new LibraryState(1, Map.of(), Map.of(), Map.of());
    }

    public LibraryState withMember(Member member) {
        var updated = new LinkedHashMap<>(members);
        updated.put(member.id(), member);
        return new LibraryState(schemaVersion, updated, copies, loans);
    }

    public LibraryState withCopy(BookCopy copy) {
        var updated = new LinkedHashMap<>(copies);
        updated.put(copy.id(), copy);
        return new LibraryState(schemaVersion, members, updated, loans);
    }

    public LibraryState withLoan(Loan loan) {
        var updated = new LinkedHashMap<>(loans);
        updated.put(loan.id(), loan);
        return new LibraryState(schemaVersion, members, copies, updated);
    }

    LibraryState withoutMember(String memberId) {
        var updated = new LinkedHashMap<>(members);
        updated.remove(memberId);
        return new LibraryState(schemaVersion, updated, copies, loans);
    }

    LibraryState withoutCopy(String copyId) {
        var updated = new LinkedHashMap<>(copies);
        updated.remove(copyId);
        return new LibraryState(schemaVersion, members, updated, loans);
    }

    public boolean hasActiveLoan(String copyId) {
        return loans.values().stream().anyMatch(l -> l.copyId().equals(copyId) && l.isActive());
    }

    public long activeCount(String memberId) {
        return loans.values().stream().filter(l -> l.memberId().equals(memberId) && l.isActive()).count();
    }

    public void validate() {
        if (schemaVersion != 1) throw new IllegalArgumentException("Unsupported data schema: " + schemaVersion);
        members.forEach((key, value) -> requireSameId(key, value.id()));
        copies.forEach((key, value) -> requireSameId(key, value.id()));
        var activeCopies = new HashSet<String>();
        var activeByMember = new HashMap<String, Integer>();
        loans.forEach((key, loan) -> {
            requireSameId(key, loan.id());
            if (!members.containsKey(loan.memberId()) || !copies.containsKey(loan.copyId())) {
                throw new IllegalArgumentException("Broken loan reference: " + loan.id());
            }
            if (loan.isActive()) {
                if (!activeCopies.add(loan.copyId())) {
                    throw new IllegalArgumentException("Duplicate active loan for copy: " + loan.copyId());
                }
                if (activeByMember.merge(loan.memberId(), 1, Integer::sum) > LibraryService.MAX_ACTIVE_LOANS) {
                    throw new IllegalArgumentException("Too many active loans for member: " + loan.memberId());
                }
            }
        });
    }

    private static void requireSameId(String key, String id) {
        if (!key.equals(id)) throw new IllegalArgumentException("Snapshot key and record ID differ: " + key);
    }
}

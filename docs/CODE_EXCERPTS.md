# Report source excerpts and IDEA screenshots

Updated 18 October 2026. Figures C1–C10 are genuine cropped captures of the PDM project displayed in IntelliJ IDEA. Code pixels were not reconstructed. Figure C10 displays the retained Maven log; it is not an IDEA test-runner screenshot. The last verification build was on 17 October 2026 and passed 37 tests.

## Figure C1 Maven release target

`pom.xml` lines 9–14

![Figure C1 Maven release target](screenshots/01-jdk21.png)

```xml
    <properties>
        <maven.compiler.release>21</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <jackson.version>2.20.1</jackson.version>
        <junit.version>5.13.4</junit.version>
    </properties>
```

## Figure C2 UTF-8 entry point

`src/main/java/cn/cjlu/library/Main.java` lines 14–18

![Figure C2 UTF-8 entry point](screenshots/05-main.png)

```java
    public static void main(String[] args) {
        PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        int result = run(args, new Scanner(System.in, StandardCharsets.UTF_8), out);
        if (result != 0) System.exit(result);
    }
```

## Figure C3 Borrowing rules

`src/main/java/cn/cjlu/library/LibraryService.java` lines 46–60

![Figure C3 Borrowing rules](screenshots/02-borrow.png)

```java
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
        Loan loan = new Loan(nextId("L", state.loans()), member.id(), copy.id(), today,
                today.plusDays(LOAN_DAYS), null);
        commit(state.withLoan(loan));
        return loan;
    }
```

## Figure C4 Catalogue search

`src/main/java/cn/cjlu/library/LibraryService.java` lines 38–44

![Figure C4 Catalogue search](screenshots/03-search.png)

```java
    public List<BookCopy> search(String query) {
        String term = Objects.requireNonNull(query).strip().toLowerCase(Locale.ROOT);
        return state.copies().values().stream().filter(c ->
                c.id().toLowerCase(Locale.ROOT).contains(term)
                || c.title().toLowerCase(Locale.ROOT).contains(term)
                || c.author().toLowerCase(Locale.ROOT).contains(term)).toList();
    }
```

## Figure C5 Commit after successful save

`src/main/java/cn/cjlu/library/LibraryService.java` lines 97–101

![Figure C5 Commit after successful save](screenshots/04-commit.png)

```java
    private void commit(LibraryState candidate) throws IOException {
        candidate.validate();
        store.save(candidate);
        state = candidate;
    }
```

## Figure C6 Atomic snapshot replacement

`src/main/java/cn/cjlu/library/JsonFileStore.java` lines 43–58

![Figure C6 Atomic snapshot replacement](screenshots/06-save.png)

```java
    @Override
    public void save(LibraryState state) throws IOException {
        state.validate();
        byte[] json = mapper.writeValueAsBytes(state);
        if (json.length > MAX_BYTES) throw new IOException("Data file would exceed the 5 MB limit.");
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), ".library-", ".tmp");
        try {
            Files.write(temporary, json);
            // No non-atomic fallback: failure must leave the previous snapshot in place.
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            // A cleanup failure must not report a committed replacement as a failed operation.
            try { Files.deleteIfExists(temporary); } catch (IOException ignored) { /* stale temp file only */ }
        }
    }
```

## Figure C7 Loan lifecycle

`src/main/java/cn/cjlu/library/Loan.java` lines 23–33

![Figure C7 Loan lifecycle](screenshots/07-loan.png)

```java
    @JsonIgnore
    public boolean isActive() { return returnedOn == null; }

    public boolean isOverdue(LocalDate today) {
        return isActive() && today.isAfter(dueDate);
    }

    public Loan returned(LocalDate today) {
        if (!isActive()) throw new IllegalArgumentException("Loan already returned.");
        return new Loan(id, memberId, copyId, borrowedOn, dueDate, today);
    }
```

## Figure C8 Due-date boundary test

`src/test/java/cn/cjlu/library/LibraryServiceTest.java` lines 125–133

![Figure C8 Due-date boundary test](screenshots/08-date-test.png)

```java
    @Test
    void overdueStartsTheDayAfterTheDueDateAndExcludesReturnedLoans() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        assertTrue(new LibraryService(store, clockOn("2026-10-31")).overdueLoans().isEmpty());
        LibraryService later = new LibraryService(store, clockOn("2026-11-01"));
        assertEquals(1, later.overdueLoans().size());
        later.returnLoan(loan.id());
        assertTrue(later.overdueLoans().isEmpty());
    }
```

## Figure C9 Save failure test

`src/test/java/cn/cjlu/library/LibraryServiceTest.java` lines 135–145

![Figure C9 Save failure test](screenshots/09-save-test.png)

```java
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
```

## Figure C10 Recorded Maven results displayed in IDEA

`docs/english-evidence-verification.log` lines 26–39

![Figure C10 Recorded Maven results displayed in IDEA](screenshots/10-test-results.png)

```text
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running cn.cjlu.library.ConsoleUITest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.398 s -- in cn.cjlu.library.ConsoleUITest
[INFO] Running cn.cjlu.library.JsonFileStoreTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.188 s -- in cn.cjlu.library.JsonFileStoreTest
[INFO] Running cn.cjlu.library.LibraryServiceTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.026 s -- in cn.cjlu.library.LibraryServiceTest
[INFO] Running cn.cjlu.library.LibraryStateTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in cn.cjlu.library.LibraryStateTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 37, Failures: 0, Errors: 0, Skipped: 0
```

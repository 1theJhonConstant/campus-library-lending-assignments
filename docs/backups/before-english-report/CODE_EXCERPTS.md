# 报告代码摘录 Report code excerpts

这些是实际源码片段，截图时请在 IDEA 打开对应位置。
These are real source excerpts; open the indicated locations in IDEA for screenshots.


## C.1 借阅规则代码 Borrowing rules

`src/main/java/cn/cjlu/library/LibraryService.java` lines 46–60

```java
    public Loan borrow(String memberId, String copyId) throws IOException {
        Member member = requireMember(memberId);
        BookCopy copy = requireCopy(copyId);
        if (state.hasActiveLoan(copy.id())) {
            throw new IllegalArgumentException("该副本已借出 / This copy is already on loan.");
        }
        if (state.activeCount(member.id()) >= MAX_ACTIVE_LOANS) {
            throw new IllegalArgumentException("已达到 3 本上限 / Maximum of 3 active loans reached.");
        }
        LocalDate today = LocalDate.now(clock);
        Loan loan = new Loan(nextId("L", state.loans()), member.id(), copy.id(), today,
                today.plusDays(LOAN_DAYS), null);
        commit(state.withLoan(loan));
        return loan;
    }
```


## C.2 保存成功后提交 Commit after a successful save

`src/main/java/cn/cjlu/library/LibraryService.java` lines 97–101

```java
    private void commit(LibraryState candidate) throws IOException {
        candidate.validate();
        store.save(candidate);
        state = candidate;
    }
```


## C.3 日期边界测试 Date boundary test

`src/test/java/cn/cjlu/library/LibraryServiceTest.java` lines 126–133

```java
    void overdueStartsTheDayAfterTheDueDateAndExcludesReturnedLoans() throws IOException {
        Loan loan = service.borrow(member.id(), book.id());
        assertTrue(new LibraryService(store, clockOn("2026-10-31")).overdueLoans().isEmpty());
        LibraryService later = new LibraryService(store, clockOn("2026-11-01"));
        assertEquals(1, later.overdueLoans().size());
        later.returnLoan(loan.id());
        assertTrue(later.overdueLoans().isEmpty());
    }
```
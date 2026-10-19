package cn.cjlu.library;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Scanner;

public final class ConsoleUI {
    private final LibraryService service;
    private final Scanner input;
    private final PrintWriter output;

    public ConsoleUI(LibraryService service, Scanner input, PrintWriter output) {
        this.service = service;
        this.input = input;
        this.output = output;
    }

    public void run() {
        output.println("校园图书借阅系统 / Campus Library Lending System");
        output.println("借阅上限 / Limit: 3 | 借期 / Period: 14 days | 今日 / Today: " + service.today());
        output.println("子步骤可输入 /cancel 返回菜单，/exit 退出 / In a form, type /cancel to return or /exit to quit.");
        while (true) {
            output.println("\n1 注册读者 / Register member    2 添加副本 / Add book copy");
            output.println("3 查询图书 / Search books       4 借书 / Borrow");
            output.println("5 还书 / Return                6 读者借阅 / Member loans");
            output.println("7 读者列表 / List members      8 逾期记录 / Overdue loans");
            output.println("9 数据概览 / Summary           0 退出 / Exit");
            try {
                switch (read("选择 / Choice: ")) {
                    case "0" -> { output.println("已退出 / Goodbye."); output.flush(); return; }
                    case "1" -> register();
                    case "2" -> addCopy();
                    case "3" -> search();
                    case "4" -> borrow();
                    case "5" -> returnLoan();
                    case "6" -> showLoans(service.loansFor(read("读者编号 / Member ID: ")));
                    case "7" -> listMembers();
                    case "8" -> showLoans(service.overdueLoans());
                    case "9" -> summary();
                    default -> output.println("请输入 0 至 9 / Enter a choice from 0 to 9.");
                }
            } catch (CancelInput e) {
                output.println("操作已取消 / Action cancelled.");
            } catch (EndOfInput e) {
                output.println("\n输入结束，已退出 / End of input. Goodbye.");
                output.flush();
                return;
            } catch (IllegalArgumentException e) {
                output.println("操作未完成 / Not completed: " + e.getMessage());
            } catch (IOException e) {
                output.println("保存失败，操作未提交 / Save failed; operation not committed: " + e.getMessage());
            }
            output.flush();
        }
    }

    private String read(String prompt) {
        output.print(prompt);
        output.flush();
        if (!input.hasNextLine()) throw new EndOfInput();
        String value = input.nextLine().strip();
        if (value.equalsIgnoreCase("/exit")) throw new EndOfInput();
        if (value.equalsIgnoreCase("/cancel")) throw new CancelInput();
        return value;
    }

    private void register() throws IOException {
        String name = read("姓名 / Name: ");
        String contact = read("联系方式 / Contact: ");
        Member member = service.registerMember(name, contact);
        output.println("注册成功 / Member registered: " + member.id() + " | " + member.name());
    }

    private void addCopy() throws IOException {
        String title = read("书名 / Title: ");
        String author = read("作者 / Author: ");
        BookCopy copy = service.addCopy(title, author);
        output.println("添加成功 / Copy added: " + copy.id() + " | " + copy.title());
    }

    private void search() {
        List<BookCopy> found = service.search(read("关键词，留空显示全部 / Query (blank = all): "));
        output.println("ID | 书名 / Title | 作者 / Author | 状态 / Status");
        for (BookCopy copy : found) {
            output.println(copy.id() + " | " + copy.title() + " | " + copy.author() + " | "
                    + (service.isAvailable(copy.id()) ? "可借 / Available" : "已借出 / On loan"));
        }
        output.println("记录数 / Records: " + found.size());
    }

    private void borrow() throws IOException {
        String member = read("读者编号 / Member ID: ");
        String copy = read("副本编号 / Copy ID: ");
        Loan loan = service.borrow(member, copy);
        output.println("借阅成功 / Borrowed: " + loan.id() + " | 到期 / Due: " + loan.dueDate());
    }

    private void returnLoan() throws IOException {
        Loan loan = service.returnLoan(read("借阅编号 / Loan ID: "));
        output.println("归还成功 / Returned: " + loan.id() + " | " + loan.returnedOn());
    }

    private void showLoans(List<Loan> loans) {
        output.println("Loan ID | Member | Copy | Borrowed | Due | Returned | Status");
        for (Loan loan : loans) {
            String status = !loan.isActive() ? "已归还 / Returned"
                    : loan.isOverdue(service.today()) ? "逾期 / Overdue" : "借阅中 / Active";
            output.println(loan.id() + " | " + loan.memberId() + " | " + loan.copyId() + " | "
                    + loan.borrowedOn() + " | " + loan.dueDate() + " | "
                    + (loan.returnedOn() == null ? "-" : loan.returnedOn()) + " | " + status);
        }
        output.println("记录数 / Records: " + loans.size());
    }

    private void listMembers() {
        output.println("ID | 姓名 / Name | 联系方式 / Contact | 在借 / Active");
        for (Member member : service.snapshot().members().values()) {
            output.println(member.id() + " | " + member.name() + " | " + member.contact() + " | "
                    + service.snapshot().activeCount(member.id()));
        }
        output.println("记录数 / Records: " + service.snapshot().members().size());
    }

    private void summary() {
        LibraryState state = service.snapshot();
        output.println("读者 / Members: " + state.members().size());
        output.println("图书副本 / Copies: " + state.copies().size());
        output.println("借阅历史 / Loan records: " + state.loans().size());
        output.println("当前借阅 / Active loans: " + state.loans().values().stream().filter(Loan::isActive).count());
        output.println("当前逾期 / Overdue loans: " + service.overdueLoans().size());
    }

    private static final class EndOfInput extends RuntimeException { }
    private static final class CancelInput extends RuntimeException { }
}

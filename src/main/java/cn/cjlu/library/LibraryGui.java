package cn.cjlu.library;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Swing view for the library desk. Menu actions are delegated to the controller. */
public final class LibraryGui {
    private static final Color INK = new Color(28, 47, 69);
    private static final Color BLUE = new Color(38, 104, 182);
    private static final Color SURFACE = new Color(244, 247, 251);
    private final LibraryDeskController controller;
    private final JFrame window = new JFrame("Campus Library Lending System");
    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel status = new JLabel("Ready");
    private final JLabel summary = new JLabel();
    private final JTextField memberName = field(15);
    private final JTextField memberContact = field(18);
    private final JTextField updateId = field(8);
    private final JTextField updateContact = field(18);
    private final JTextField title = field(18);
    private final JTextField author = field(15);
    private final JTextField search = field(22);
    private final JTextField borrowMember = field(8);
    private final JTextField borrowCopy = field(8);
    private final JTextField returnId = field(8);
    private final JTextField historyMember = field(8);
    private final DefaultTableModel members = tableModel("ID", "Name", "Contact", "Active loans");
    private final DefaultTableModel copies = tableModel("ID", "Title", "Author", "Availability");
    private final DefaultTableModel loans = tableModel("Loan", "Member", "Copy", "Borrowed", "Due", "Returned", "Status");
    private final DefaultTableModel overdue = tableModel("Loan", "Member", "Copy", "Due");

    LibraryGui(LibraryDeskController controller) {
        this.controller = controller;
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.setMinimumSize(new Dimension(920, 620));
        window.setSize(1120, 760);
        window.setLocationByPlatform(true);
        window.getContentPane().setBackground(SURFACE);
        window.setLayout(new BorderLayout());

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(INK);
        header.setBorder(BorderFactory.createEmptyBorder(18, 25, 18, 25));
        JLabel heading = new JLabel("CAMPUS LIBRARY  |  校园图书借阅系统");
        heading.setForeground(Color.WHITE);
        heading.setFont(new Font("Dialog", Font.BOLD, 22));
        header.add(heading, BorderLayout.WEST);
        JLabel caption = new JLabel("Embedded Derby  •  Local library desk");
        caption.setForeground(new Color(214, 228, 247));
        header.add(caption, BorderLayout.EAST);
        window.add(header, BorderLayout.NORTH);

        tabs.setFont(new Font("Dialog", Font.PLAIN, 14));
        tabs.addTab("Overview  概览", overviewPanel());
        tabs.addTab("Members  读者", membersPanel());
        tabs.addTab("Catalogue  图书", cataloguePanel());
        tabs.addTab("Loans  借还", loansPanel());
        tabs.addTab("Overdue  逾期", overduePanel());
        window.add(tabs, BorderLayout.CENTER);

        status.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));
        status.setOpaque(true);
        status.setBackground(new Color(226, 235, 247));
        status.setForeground(INK);
        window.add(status, BorderLayout.SOUTH);
        try { refreshAll(); } catch (IOException e) { error(e); }
    }

    public void show() { window.setVisible(true); }

    private JPanel overviewPanel() {
        JPanel panel = page("Library overview");
        summary.setFont(new Font("Dialog", Font.BOLD, 19));
        summary.setForeground(INK);
        JPanel metrics = new JPanel(new BorderLayout());
        metrics.setBackground(Color.WHITE);
        metrics.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(215, 225, 236)),BorderFactory.createEmptyBorder(35, 28, 35, 28)));
        metrics.add(summary,BorderLayout.CENTER);
        panel.add(metrics,BorderLayout.CENTER);
        JPanel controls = row();
        controls.add(button("Refresh data", () -> {
            refreshAll();
            message("Desk data refreshed.");
        }));
        controls.add(new JLabel("Borrowing limit: 3 active copies  •  Loan period: 14 days  •  Due day is not overdue"));
        panel.add(controls,BorderLayout.SOUTH);
        return panel;
    }

    private JPanel membersPanel() {
        JPanel panel = page("Member records");
        JPanel forms = new JPanel(new GridLayout(2,1,0,8));forms.setOpaque(false);
        JPanel register = row();
        register.add(new JLabel("Name"));register.add(memberName);
        register.add(new JLabel("Contact"));register.add(memberContact);
        register.add(button("Register", () -> {
            Member added = controller.register(memberName.getText(), memberContact.getText());
            memberName.setText("");
            memberContact.setText("");
            afterSave("Member registered: " + added.id());
        }));
        JPanel update = row();
        update.add(new JLabel("Member ID"));update.add(updateId);
        update.add(new JLabel("New contact"));update.add(updateContact);
        update.add(button("Update contact", () -> {
            controller.updateContact(updateId.getText(), updateContact.getText());
            afterSave("Contact updated for " + updateId.getText().strip() + ".");
        }));
        JTable table = new JTable(members);style(table);
        update.add(button("Use selected member for loan", () -> {
            int selected = selectedModelRow(table, "Select a member in the table first.");
            borrowMember.setText(members.getValueAt(selected, 0).toString());
            tabs.setSelectedIndex(3);
            borrowCopy.requestFocusInWindow();
            message("Member selected. Enter a copy ID or choose a copy in Catalogue.");
        }));
        forms.add(register);forms.add(update);panel.add(forms,BorderLayout.NORTH);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow()>=0) {
                int row=table.convertRowIndexToModel(table.getSelectedRow());
                String id=members.getValueAt(row,0).toString();
                updateId.setText(id);
                updateContact.setText(members.getValueAt(row,2).toString());
            }
        });
        panel.add(new JScrollPane(table),BorderLayout.CENTER);return panel;
    }

    private JPanel cataloguePanel() {
        JPanel panel=page("Physical book copies");
        JPanel forms=new JPanel(new GridLayout(2,1,0,8));forms.setOpaque(false);
        JPanel add=row();add.add(new JLabel("Title"));add.add(title);add.add(new JLabel("Author"));add.add(author);
        add.add(button("Add copy", () -> {
            BookCopy copy = controller.addCopy(title.getText(), author.getText());
            title.setText("");
            author.setText("");
            afterSave("Copy added: " + copy.id());
        }));
        JPanel find = row();
        find.add(new JLabel("ID, title or author"));
        find.add(search);
        JButton searchButton = button("Search", this::runCatalogueSearch);
        search.addActionListener(e -> searchButton.doClick());
        find.add(searchButton);
        find.add(button("Show all", () -> {
            search.setText("");
            runCatalogueSearch();
        }));
        JTable table = new JTable(copies);
        style(table);
        find.add(button("Use selected copy for loan", () -> {
            int selected = selectedModelRow(table, "Select an available copy in the table first.");
            String copyId = copies.getValueAt(selected, 0).toString();
            if (controller.snapshot().hasActiveLoan(copyId)) {
                throw new IllegalArgumentException("This copy is already on loan. Select an available copy.");
            }
            borrowCopy.setText(copyId);
            tabs.setSelectedIndex(3);
            borrowMember.requestFocusInWindow();
            message("Copy " + copyId + " selected. Check the member ID, then select Borrow.");
        }));
        forms.add(add);forms.add(find);panel.add(forms,BorderLayout.NORTH);
        panel.add(new JScrollPane(table),BorderLayout.CENTER);return panel;
    }

    private JPanel loansPanel() {
        JPanel panel=page("Borrowing and return history");
        JPanel forms=new JPanel(new GridLayout(3,1,0,5));forms.setOpaque(false);
        JPanel borrow=row();borrow.add(new JLabel("Member ID"));borrow.add(borrowMember);borrow.add(new JLabel("Copy ID"));borrow.add(borrowCopy);
        borrow.add(button("Borrow", () -> {
            Loan loan = controller.borrow(borrowMember.getText(), borrowCopy.getText());
            borrowCopy.setText("");
            returnId.setText(loan.id());
            afterSave("Borrowed " + loan.id() + " · Due " + loan.dueDate());
        }));
        borrow.add(button("Clear loan fields", () -> {
            borrowMember.setText("");
            borrowCopy.setText("");
            returnId.setText("");
            message("Loan fields cleared.");
        }));
        JPanel ret = row();
        ret.add(new JLabel("Loan ID"));
        ret.add(returnId);
        ret.add(button("Return", () -> {
            Loan loan = controller.returnLoan(returnId.getText());
            returnId.setText("");
            afterSave("Returned " + loan.id() + ".");
        }));
        ret.add(new JLabel("Select an active row below to fill the loan ID."));
        JPanel filter = row();
        filter.add(new JLabel("Member ID for history"));
        filter.add(historyMember);
        JButton filterButton = button("View history", () -> {
            showLoans(controller.applyHistoryFilter(historyMember.getText()));
            message(loans.getRowCount() + " loan record(s) for "
                    + (historyMember.getText().isBlank() ? "all members." : historyMember.getText().strip() + "."));
        });
        historyMember.addActionListener(e -> filterButton.doClick());
        filter.add(filterButton);
        filter.add(button("Show all loans", () -> {
            showLoans(controller.applyHistoryFilter(""));
            historyMember.setText("");
            message("Showing all " + loans.getRowCount() + " loan record(s).");
        }));
        forms.add(borrow);forms.add(ret);forms.add(filter);panel.add(forms,BorderLayout.NORTH);
        JTable table=new JTable(loans);style(table);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || table.getSelectedRow() < 0) return;
            int row = table.convertRowIndexToModel(table.getSelectedRow());
            String loanId = loans.getValueAt(row, 0).toString();
            returnId.setText(loans.getValueAt(row, 5).equals("–") ? loanId : "");
        });
        panel.add(new JScrollPane(table),BorderLayout.CENTER);return panel;
    }

    private JPanel overduePanel() {
        JPanel panel=page("Overdue active loans");
        JPanel controls=row();controls.add(new JLabel("A loan becomes overdue the day after its due date."));
        controls.add(button("Refresh overdue", () -> {
            refreshOverdue();
            message(overdue.getRowCount() + " overdue loan(s).");
        }));
        panel.add(controls,BorderLayout.NORTH);
        JTable table=new JTable(overdue);style(table);panel.add(new JScrollPane(table),BorderLayout.CENTER);return panel;
    }

    private void refreshAll() throws IOException {
        LibraryState snapshot = controller.snapshot();
        refreshOverdue();
        summary.setText("Members  " + snapshot.members().size() + "     Copies  " + snapshot.copies().size()
                + "     Active loans  " + snapshot.loans().values().stream().filter(Loan::isActive).count()
                + "     Overdue  " + overdue.getRowCount());
        List<Member> records = controller.members();
        clear(members);
        for (Member m : records) {
            members.addRow(new Object[]{m.id(), m.name(), m.contact(), snapshot.activeCount(m.id())});
        }
        refreshCopies();
        showLoans(controller.history());
    }

    private void afterSave(String success) {
        try {
            refreshAll();
            message(success);
        } catch (IOException e) {
            message(success + " Display refresh failed. Use Refresh data in Overview.");
        }
    }

    private void refreshCopies() throws IOException {
        List<BookCopy> records = controller.copies(search.getText());
        clear(copies);
        for (BookCopy copy : records) {
            String availability = controller.snapshot().hasActiveLoan(copy.id()) ? "On loan" : "Available";
            copies.addRow(new Object[]{copy.id(), copy.title(), copy.author(), availability});
        }
    }

    private void runCatalogueSearch() throws IOException {
        refreshCopies();
        message("Catalogue: " + copies.getRowCount() + " result(s).");
    }

    private void showLoans(List<Loan> records) {
        clear(loans);
        LocalDate today = controller.today();
        for (Loan loan : records) {
            String state = !loan.isActive() ? "Returned" : loan.isOverdue(today) ? "Overdue" : "Active";
            loans.addRow(new Object[]{loan.id(), loan.memberId(), loan.copyId(), loan.borrowedOn(),
                    loan.dueDate(), loan.returnedOn() == null ? "–" : loan.returnedOn(), state});
        }
    }

    private void refreshOverdue() throws IOException {
        List<Loan> records = controller.overdueLoans();
        clear(overdue);
        for (Loan loan : records) {
            overdue.addRow(new Object[]{loan.id(), loan.memberId(), loan.copyId(), loan.dueDate()});
        }
    }

    private static int selectedModelRow(JTable table, String message) {
        int selected = table.getSelectedRow();
        if (selected < 0) throw new IllegalArgumentException(message);
        return table.convertRowIndexToModel(selected);
    }
    private void message(String text){status.setText(text);}
    private void error(Exception e){message("Action not completed: "+e.getMessage());JOptionPane.showMessageDialog(window,e.getMessage(),"Action not completed",JOptionPane.ERROR_MESSAGE);}
    private JButton button(String label,Task task){JButton b=new JButton(label);b.setBackground(BLUE);b.setForeground(Color.WHITE);b.setFocusPainted(false);b.addActionListener(e->{try{task.run();}catch(IOException|IllegalArgumentException ex){error(ex);}});return b;}
    private static JPanel page(String heading){
        JPanel p=new JPanel(new BorderLayout(0,16));p.setBackground(SURFACE);
        TitledBorder title=BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(8,0,0,0),heading);
        title.setTitleFont(new Font("Dialog",Font.BOLD,19));title.setTitleColor(INK);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(15,22,22,22),title));
        return p;
    }
    private static JPanel row(){JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,9,6));p.setOpaque(false);return p;}
    private static JTextField field(int columns){JTextField f=new JTextField(columns);f.setFont(new Font("Dialog",Font.PLAIN,14));return f;}
    private static DefaultTableModel tableModel(String... names){return new DefaultTableModel(names,0){@Override public boolean isCellEditable(int r,int c){return false;}};}
    private static void clear(DefaultTableModel model){model.setRowCount(0);}
    private static void style(JTable table){table.setRowHeight(29);table.setFillsViewportHeight(true);table.setAutoCreateRowSorter(true);table.setFont(new Font("Dialog",Font.PLAIN,13));table.getTableHeader().setFont(new Font("Dialog",Font.BOLD,13));table.setSelectionBackground(new Color(216,232,252));table.setSelectionForeground(INK);}
    @FunctionalInterface private interface Task{void run() throws IOException;}
}

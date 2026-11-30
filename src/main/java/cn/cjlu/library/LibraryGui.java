package cn.cjlu.library;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Swing desk window. Each module is built once, so navigating preserves its input. */
public final class LibraryGui {
    private static final Color INK = new Color(0x1C302C);
    private static final Color MUTED = new Color(0x50645D);
    private static final Color ACCENT = new Color(0x176457);
    private static final Color HIGHLIGHT = new Color(0xDCEDE6);
    private static final Color CANVAS = new Color(0xF7F9F7);
    private static final Color SIDEBAR = new Color(0xEEF3EF);
    private static final Color LINE = new Color(0xD4DFD9);
    private static final Color WHITE = Color.WHITE;
    private static final Color ERROR = new Color(0xA52B34);
    private static final Color WARNING = new Color(0x8A4923);

    private final LibraryDeskController controller;
    private final JFrame window = new JFrame("Campus Library Lending System");
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);
    private final Map<Page, JToggleButton> navigation = new EnumMap<>(Page.class);
    private final Map<Page, JButton> metrics = new EnumMap<>(Page.class);
    private final JLabel status = label("Ready", 13, Font.PLAIN, MUTED);
    private final JLabel catalogueResults = label("All book copies", 13, Font.PLAIN, MUTED);
    private final JLabel historyFeedback = label("Showing all members.", 13, Font.PLAIN, MUTED);

    private final JTextField memberName = field("member-name");
    private final JTextField memberContact = field("member-contact");
    private final JTextField updateId = field("update-id");
    private final JTextField updateContact = field("update-contact");
    private final JTextField title = field("book-title");
    private final JTextField author = field("book-author");
    private final JTextField search = field("catalogue-search");
    private final JTextField borrowMember = field("borrow-member");
    private final JTextField borrowCopy = field("borrow-copy");
    private final JTextField returnId = field("return-id");
    private final JTextField historyMember = field("history-member");
    private String catalogueFilter = "";

    private final DefaultTableModel members = tableModel("ID", "Name", "Contact", "Active loans");
    private final DefaultTableModel copies = tableModel("Copy ID", "Title", "Author", "Availability");
    private final DefaultTableModel loans = tableModel("Loan ID", "Member", "Copy", "Borrowed", "Due", "Returned", "Status");
    private final DefaultTableModel overdue = tableModel("Loan ID", "Member", "Copy", "Due");

    LibraryGui(LibraryDeskController controller) {
        this.controller = controller;
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.setMinimumSize(new Dimension(940, 620));
        window.setSize(1160, 760);
        window.setLocationByPlatform(true);
        window.setLayout(new BorderLayout());
        window.add(sidebar(), BorderLayout.WEST);

        cards.setName("workspace-cards");
        cards.add(overviewPanel(), Page.OVERVIEW.name());
        cards.add(membersPanel(), Page.MEMBERS.name());
        cards.add(cataloguePanel(), Page.CATALOGUE.name());
        cards.add(loansPanel(), Page.LOANS.name());
        cards.add(overduePanel(), Page.OVERDUE.name());
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.add(cards, BorderLayout.CENTER);
        status.setName("desk-status");
        status.setOpaque(true);
        status.setBackground(WHITE);
        status.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, LINE),
                BorderFactory.createEmptyBorder(11, 28, 11, 28)));
        workspace.add(status, BorderLayout.SOUTH);
        window.add(workspace, BorderLayout.CENTER);

        open(Page.OVERVIEW);
        try {
            refreshAll();
        } catch (IOException e) {
            error(e);
        }
    }

    public void show() {
        window.setVisible(true);
    }

    private JPanel sidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 32));
        sidebar.setPreferredSize(new Dimension(188, 0));
        sidebar.setBackground(SIDEBAR);
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, LINE),
                BorderFactory.createEmptyBorder(28, 17, 22, 17)));
        JLabel brand = label("<html>Campus<br>Library</html>", 25, Font.BOLD, INK);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 0));
        sidebar.add(brand, BorderLayout.NORTH);

        JPanel menu = new JPanel(new GridLayout(0, 1, 0, 7));
        menu.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (Page page : Page.values()) {
            JToggleButton item = new JToggleButton(page.label);
            item.setName("nav-" + page.name());
            styleButton(item);
            item.setHorizontalAlignment(SwingConstants.LEFT);
            item.setMnemonic(page.mnemonic);
            item.addActionListener(e -> open(page));
            group.add(item);
            menu.add(item);
            navigation.put(page, item);
        }
        JPanel menuPosition = new JPanel(new BorderLayout());
        menuPosition.setOpaque(false);
        menuPosition.add(menu, BorderLayout.NORTH);
        sidebar.add(menuPosition, BorderLayout.CENTER);
        return sidebar;
    }

    private void open(Page page) {
        cardLayout.show(cards, page.name());
        navigation.forEach((target, item) -> {
            boolean selected = target == page;
            item.setSelected(selected);
            item.setFont(font(14, selected ? Font.BOLD : Font.PLAIN));
            item.setBackground(selected ? HIGHLIGHT : SIDEBAR);
            item.setForeground(selected ? ACCENT : INK);
            item.setBorder(buttonBorder(selected ? LINE : SIDEBAR));
        });
    }

    private JPanel overviewPanel() {
        JPanel grid = new JPanel(new GridLayout(2, 2, 14, 14));
        grid.setOpaque(false);
        grid.setPreferredSize(new Dimension(700, 236));
        for (Page target : List.of(Page.MEMBERS, Page.CATALOGUE, Page.LOANS, Page.OVERDUE)) {
            JButton metric = button("", false, () -> open(target));
            metric.setName("metric-" + target.name());
            metric.getAccessibleContext().setAccessibleDescription("Open " + target.label);
            metric.setHorizontalAlignment(SwingConstants.LEFT);
            metric.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(LINE), BorderFactory.createEmptyBorder(11, 19, 11, 19)));
            grid.add(metric);
            metrics.put(target, metric);
        }

        JPanel rules = card("Borrowing policy", label(
                LibraryService.MAX_ACTIVE_LOANS + " active loans per member   ·   "
                        + LibraryService.LOAN_DAYS + " days per loan   ·   Overdue from the day after the due date",
                13, Font.PLAIN, MUTED));
        JPanel body = stack(grid, rules);
        JButton reload = button("Refresh data", false, () -> {
            refreshAll();
            message("Desk data refreshed.");
        });
        return page(Page.OVERVIEW, reload, body, null);
    }

    private JPanel membersPanel() {
        JTable table = table("members-table", members, -1, 90, 190, 290, 100);
        JButton register = button("Register", true, () -> {
            Member added = controller.register(memberName.getText(), memberContact.getText());
            memberName.setText("");
            memberContact.setText("");
            afterSave("Member registered: " + added.id());
        });
        JButton update = button("Update contact", false, () -> {
            controller.updateContact(updateId.getText(), updateContact.getText());
            afterSave("Contact updated for " + updateId.getText().strip() + ".");
        });
        JButton handoff = button("Use selected member for loan", false, () -> {
            String id = selectedId(table, "Select a member in the table first.");
            borrowMember.setText(id);
            open(Page.LOANS);
            borrowCopy.requestFocusInWindow();
            message("Member " + id + " selected. Enter a copy ID or choose a copy in Catalogue.");
        });
        JButton delete = deleteButton("Delete member", () -> {
            String id = selectedId(table, "Select the member you want to delete.");
            Member member = controller.memberForDeletion(id);
            if (!confirmDeletion("member", id, member.name())) {
                return;
            }
            boolean resetHistory = controller.deleteMember(id);
            if (updateId.getText().strip().equals(id)) {
                updateId.setText("");
                updateContact.setText("");
            }
            clearIfMatches(borrowMember, id);
            clearIfMatches(historyMember, id);
            if (resetHistory) {
                showHistoryScope("");
            }
            afterSave("Deleted member " + id + ".");
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || table.getSelectedRow() < 0) {
                return;
            }
            int row = table.convertRowIndexToModel(table.getSelectedRow());
            updateId.setText(members.getValueAt(row, 0).toString());
            updateContact.setText(members.getValueAt(row, 2).toString());
        });
        JPanel forms = stack(
                card("Register member", fieldRow(
                        new JComponent[]{input("Name", memberName), input("Contact", memberContact)}, register)),
                card("Update contact details", fieldRow(
                        new JComponent[]{input("Member ID", updateId), input("New contact", updateContact)}, update)));
        return page(Page.MEMBERS, null, forms, tableCard("Member records", actionGroup(handoff, delete), null, table));
    }

    private JPanel cataloguePanel() {
        JTable table = table("catalogue-table", copies, 3, 90, 245, 175, 115);
        JButton add = button("Add copy", true, () -> {
            BookCopy copy = controller.addCopy(title.getText(), author.getText());
            title.setText("");
            author.setText("");
            afterSave("Copy added: " + copy.id());
        });
        JButton find = button("Search", true, () -> searchCatalogue(search.getText()));
        search.addActionListener(e -> find.doClick());
        JButton reset = button("Show all", false, () -> {
            searchCatalogue("");
            search.setText("");
        });
        JButton handoff = button("Use selected copy for loan", false, () -> {
            String id = selectedId(table, "Select a copy in the table first.");
            if (controller.snapshot().hasActiveLoan(id)) {
                throw new IllegalArgumentException("Copy " + id + " is already on loan. Select an available copy.");
            }
            borrowCopy.setText(id);
            open(Page.LOANS);
            borrowMember.requestFocusInWindow();
            message("Copy " + id + " selected. Check the member ID, then select Borrow.");
        });
        JButton delete = deleteButton("Delete copy", () -> {
            String id = selectedId(table, "Select the copy you want to delete.");
            BookCopy copy = controller.copyForDeletion(id);
            if (!confirmDeletion("copy", id, copy.title())) {
                return;
            }
            controller.deleteCopy(id);
            clearIfMatches(borrowCopy, id);
            afterSave("Deleted copy " + id + ".");
        });
        JPanel addForm = card("Add a physical copy", fieldRow(
                new JComponent[]{input("Title", title), input("Author", author)}, add));
        catalogueResults.setName("catalogue-results");
        JPanel filter = stack(fieldRow(new JComponent[]{input("Search by copy ID, title or author", search)}, find, reset),
                catalogueResults);
        return page(Page.CATALOGUE, null, addForm, tableCard("Book copies", actionGroup(handoff, delete), filter, table));
    }

    private JPanel loansPanel() {
        JTable table = table("loans-table", loans, 6, 86, 88, 88, 108, 108, 108, 93);
        returnId.setToolTipText("Select an active loan in the history to fill its ID.");
        JButton borrow = button("Borrow", true, () -> {
            Loan loan = controller.borrow(borrowMember.getText(), borrowCopy.getText());
            borrowCopy.setText("");
            returnId.setText(loan.id());
            afterSave("Borrowed " + loan.id() + " · Due " + loan.dueDate());
        });
        JButton returnLoan = button("Return", true, () -> {
            Loan loan = controller.returnLoan(returnId.getText());
            returnId.setText("");
            afterSave("Returned " + loan.id() + ".");
        });
        JButton clear = button("Clear loan fields", false, () -> {
            borrowMember.setText("");
            borrowCopy.setText("");
            returnId.setText("");
            table.clearSelection();
            message("Loan fields cleared.");
        });
        JPanel actions = new JPanel(new GridLayout(1, 2, 12, 0));
        actions.setOpaque(false);
        actions.add(card("Borrow a copy", fieldRow(
                new JComponent[]{input("Member ID", borrowMember), input("Copy ID", borrowCopy)}, borrow)));
        actions.add(card("Return a copy", fieldRow(new JComponent[]{input("Loan ID", returnId)}, returnLoan)));

        JButton view = button("View history", true, () -> filterHistory(historyMember.getText()));
        historyMember.addActionListener(e -> view.doClick());
        JButton all = button("Show all loans", false, () -> {
            filterHistory("");
            historyMember.setText("");
        });
        historyFeedback.setName("history-feedback");
        JPanel filter = stack(fieldRow(new JComponent[]{input("Member ID for history", historyMember)}, view, all),
                historyFeedback);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || table.getSelectedRow() < 0) {
                return;
            }
            int row = table.convertRowIndexToModel(table.getSelectedRow());
            returnId.setText(loans.getValueAt(row, 5).equals("–") ? loans.getValueAt(row, 0).toString() : "");
        });
        return page(Page.LOANS, clear, actions, tableCard("Loan history", null, filter, table));
    }

    private JPanel overduePanel() {
        JButton refresh = button("Refresh overdue", false, () -> {
            refreshOverdue();
            message(overdue.getRowCount() + " overdue loan(s).");
        });
        JTable table = table("overdue-table", overdue, -1, 120, 150, 150, 160);
        table.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(3, SortOrder.ASCENDING),
                new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        JPanel list = tableCard("Overdue active loans", null,
                label("Due day is included in the loan period.", 13, Font.PLAIN, MUTED), table);
        return page(Page.OVERDUE, refresh, null, list);
    }

    private void refreshAll() throws IOException {
        List<Member> readers = controller.members();
        LibraryState snapshot = controller.snapshot();
        members.setRowCount(0);
        for (Member member : readers) {
            members.addRow(new Object[]{member.id(), member.name(), member.contact(), snapshot.activeCount(member.id())});
        }
        showCopies(controller.copies(catalogueFilter));
        showLoans(controller.history());
        refreshOverdue();
        setMetric(Page.MEMBERS, "Members", snapshot.members().size());
        setMetric(Page.CATALOGUE, "Book copies", snapshot.copies().size());
        setMetric(Page.LOANS, "Active loans", snapshot.loans().values().stream().filter(Loan::isActive).count());
    }

    private void setMetric(Page target, String caption, long count) {
        JButton metric = metrics.get(target);
        metric.setText("<html><span style='color:#176457;font-size:25pt'>" + count + "</span>"
                + "<br><span style='color:#1C302C'>" + caption + " &nbsp; ›</span></html>");
        metric.getAccessibleContext().setAccessibleName(caption + ": " + count);
    }

    private void afterSave(String success) {
        try {
            refreshAll();
            message(success);
        } catch (IOException e) {
            feedback(success + " Display refresh failed. Use Refresh data in Overview.", WARNING);
        }
    }

    private void searchCatalogue(String query) throws IOException {
        String filter = query.strip();
        List<BookCopy> results = controller.copies(filter);
        catalogueFilter = filter;
        showCopies(results);
        message("Catalogue updated.");
    }

    private void showCopies(List<BookCopy> records) {
        copies.setRowCount(0);
        var snapshot = controller.snapshot();
        for (BookCopy copy : records) {
            String availability = snapshot.hasActiveLoan(copy.id()) ? "On loan" : "Available";
            copies.addRow(new Object[]{copy.id(), copy.title(), copy.author(), availability});
        }
        String unit = records.size() == 1 ? "copy" : "copies";
        catalogueResults.setText(catalogueFilter.isEmpty()
                ? records.size() + " " + unit + " in catalogue."
                : records.size() + " matching " + unit + ".");
    }

    private void filterHistory(String entered) throws IOException {
        try {
            List<Loan> result = controller.applyHistoryFilter(entered);
            showLoans(result);
            showHistoryScope(entered.strip());
            message(result.size() + " loan record(s) shown.");
        } catch (IllegalArgumentException e) {
            historyMember.setBorder(fieldBorder(ERROR));
            historyFeedback.setForeground(ERROR);
            historyFeedback.setText("Check the member ID in Members. Previous results are still shown.");
            error(e);
            historyMember.requestFocusInWindow();
        }
    }

    private void showHistoryScope(String memberId) {
        historyMember.setBorder(fieldBorder(LINE));
        historyFeedback.setForeground(MUTED);
        historyFeedback.setText(memberId.isEmpty() ? "Showing all members." : "Showing loans for " + memberId + ".");
    }

    private void showLoans(List<Loan> records) {
        loans.setRowCount(0);
        LocalDate today = controller.today();
        for (Loan loan : records) {
            String state = !loan.isActive() ? "Returned" : loan.isOverdue(today) ? "Overdue" : "Active";
            loans.addRow(new Object[]{loan.id(), loan.memberId(), loan.copyId(), loan.borrowedOn(),
                    loan.dueDate(), loan.returnedOn() == null ? "–" : loan.returnedOn(), state});
        }
    }

    private void refreshOverdue() throws IOException {
        List<Loan> records = controller.overdueLoans();
        overdue.setRowCount(0);
        for (Loan loan : records) {
            overdue.addRow(new Object[]{loan.id(), loan.memberId(), loan.copyId(), loan.dueDate()});
        }
        setMetric(Page.OVERDUE, "Overdue loans", records.size());
    }

    private static String selectedId(JTable table, String error) {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            throw new IllegalArgumentException(error);
        }
        return table.getValueAt(selected, 0).toString();
    }

    private static void clearIfMatches(JTextField field, String id) {
        if (field.getText().strip().equals(id)) {
            field.setText("");
        }
    }

    private boolean confirmDeletion(String entity, String id, String name) {
        Object[] options = {"Delete", "Cancel"};
        int result = JOptionPane.showOptionDialog(window,
                "Delete " + entity + " " + id + "?\n" + name + "\nThis action cannot be undone.",
                "Confirm deletion", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
        if (result == 0) {
            return true;
        }
        message("Deletion cancelled.");
        return false;
    }

    private void message(String text) {
        feedback(text, ACCENT);
    }

    private void error(Exception e) {
        feedback("Action not completed: " + e.getMessage(), ERROR);
    }

    private void feedback(String text, Color tone) {
        status.setForeground(tone);
        status.setText(text);
        status.setToolTipText(text);
    }

    private JButton button(String caption, boolean primary, Task task) {
        JButton button = new JButton(caption);
        styleButton(button);
        button.setBackground(primary ? ACCENT : WHITE);
        button.setForeground(primary ? WHITE : ACCENT);
        button.setBorder(buttonBorder(primary ? ACCENT : LINE));
        button.addActionListener(e -> {
            try {
                task.run();
            } catch (IOException | IllegalArgumentException ex) {
                error(ex);
            }
        });
        return button;
    }

    private JButton deleteButton(String caption, Task task) {
        JButton button = button(caption, false, task);
        button.setForeground(ERROR);
        button.setToolTipText("Records linked to a loan are kept for history.");
        return button;
    }

    private static void styleButton(AbstractButton button) {
        button.setFont(font(13, Font.BOLD));
        button.setContentAreaFilled(false);
        button.setOpaque(true);
    }

    private static Border buttonBorder(Color edge) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(edge),
                BorderFactory.createEmptyBorder(9, 13, 9, 13));
    }

    private static JPanel page(Page page, JComponent action, JComponent top, JComponent fill) {
        JPanel panel = new JPanel(new BorderLayout(0, 17));
        panel.setName("page-" + page.name());
        panel.setBackground(CANVAS);
        panel.setBorder(BorderFactory.createEmptyBorder(24, 27, 20, 27));
        JPanel heading = toolbar(label(page.label, 32, Font.BOLD, INK), action);
        if (top != null) {
            panel.add(stack(heading, top), BorderLayout.NORTH);
        } else {
            panel.add(heading, BorderLayout.NORTH);
        }
        if (fill != null) {
            panel.add(fill, BorderLayout.CENTER);
        }
        return panel;
    }

    private static JPanel card(String title, JComponent content) {
        JPanel panel = whiteCard();
        panel.add(label(title, 15, Font.BOLD, INK), BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    private static JPanel tableCard(String heading, JComponent action, JComponent filters, JTable table) {
        JPanel panel = whiteCard();
        JPanel bar = toolbar(label(heading, 15, Font.BOLD, INK), action);
        panel.add(filters == null ? bar : stack(bar, filters), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(WHITE);
        scroll.setBorder(BorderFactory.createLineBorder(LINE));
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private static JPanel whiteCard() {
        JPanel panel = new JPanel(new BorderLayout(0, 9));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                BorderFactory.createEmptyBorder(11, 14, 11, 14)));
        return panel;
    }

    private static JPanel toolbar(JComponent heading, JComponent action) {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);
        bar.add(heading, BorderLayout.CENTER);
        if (action != null) {
            bar.add(action, BorderLayout.EAST);
        }
        return bar;
    }

    private static JPanel stack(JComponent... parts) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        for (JComponent part : parts) {
            if (panel.getComponentCount() > 0) {
                panel.add(Box.createVerticalStrut(9));
            }
            part.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(part);
        }
        return panel;
    }

    private static JPanel fieldRow(JComponent[] entries, JButton... actions) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        JPanel fields = new JPanel(new GridLayout(1, entries.length, 10, 0));
        fields.setOpaque(false);
        for (JComponent entry : entries) {
            fields.add(entry);
        }
        row.add(fields, BorderLayout.CENTER);
        JPanel end = new JPanel(new BorderLayout());
        end.setOpaque(false);
        end.add(actionGroup(actions), BorderLayout.SOUTH);
        row.add(end, BorderLayout.EAST);
        return row;
    }

    private static JPanel actionGroup(JButton... actions) {
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        for (JButton action : actions) {
            if (buttons.getComponentCount() > 0) {
                buttons.add(Box.createHorizontalStrut(7));
            }
            buttons.add(action);
        }
        return buttons;
    }

    private static JPanel input(String caption, JTextField field) {
        JPanel input = new JPanel(new BorderLayout(0, 5));
        input.setOpaque(false);
        JLabel name = label(caption, 12, Font.BOLD, MUTED);
        name.setLabelFor(field);
        input.add(name, BorderLayout.NORTH);
        input.add(field, BorderLayout.CENTER);
        return input;
    }

    private static JTextField field(String name) {
        JTextField field = new JTextField(8);
        field.setName(name);
        field.setFont(font(14, Font.PLAIN));
        field.setForeground(INK);
        field.setBorder(fieldBorder(LINE));
        field.setPreferredSize(new Dimension(118, 35));
        return field;
    }

    private static Border fieldBorder(Color edge) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(edge),
                BorderFactory.createEmptyBorder(5, 9, 5, 9));
    }

    private static JLabel label(String text, int size, int weight, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font(size, weight));
        label.setForeground(color);
        return label;
    }

    private static Font font(int size, int weight) {
        return new Font("Dialog", weight, size);
    }

    private static DefaultTableModel tableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static JTable table(String name, DefaultTableModel model, int statusColumn, int... widths) {
        JTable table = new JTable(model);
        table.setName(name);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setRowHeight(34);
        table.setFont(font(13, Font.PLAIN));
        table.setDefaultRenderer(Object.class, new RowRenderer(false));
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        if (statusColumn >= 0) {
            table.getColumnModel().getColumn(statusColumn).setCellRenderer(new RowRenderer(true));
        }
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setDefaultRenderer(new RowRenderer(false));
        return table;
    }

    private static final class RowRenderer extends DefaultTableCellRenderer {
        private final boolean showStatus;

        private RowRenderer(boolean showStatus) {
            this.showStatus = showStatus;
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean selected, boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            boolean header = row < 0;
            setFont(font(header ? 12 : 13, header || showStatus ? Font.BOLD : Font.PLAIN));
            setBackground(header ? SIDEBAR : selected ? HIGHLIGHT : row % 2 == 0 ? WHITE : CANVAS);
            setForeground(header ? MUTED : showStatus ? statusColor(String.valueOf(value)) : INK);
            if (!focused) {
                setBorder(BorderFactory.createEmptyBorder(header ? 7 : 0, 11, header ? 7 : 0, 8));
            }
            setToolTipText(header || value == null ? null : value.toString());
            return this;
        }

        private static Color statusColor(String status) {
            return switch (status) {
                case "Available", "Active" -> ACCENT;
                case "On loan" -> WARNING;
                case "Overdue" -> LibraryGui.ERROR;
                default -> MUTED;
            };
        }
    }

    private enum Page {
        OVERVIEW("Overview", 'O'), MEMBERS("Members", 'M'), CATALOGUE("Catalogue", 'C'),
        LOANS("Loans", 'L'), OVERDUE("Overdue", 'V');

        private final String label;
        private final char mnemonic;

        Page(String label, char mnemonic) {
            this.label = label;
            this.mnemonic = mnemonic;
        }
    }

    @FunctionalInterface
    private interface Task {
        void run() throws IOException;
    }
}

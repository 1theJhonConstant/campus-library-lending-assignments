package cn.cjlu.library;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** JDBC access layer for the Assignment 2 embedded database. No server is required. */
public final class DerbyLibraryStore extends AbstractLibraryStore {
    private final Path directory;
    private final String url;

    public DerbyLibraryStore(Path directory) throws IOException {
        super(Objects.requireNonNull(directory).toAbsolutePath().normalize().toString());
        this.directory = directory.toAbsolutePath().normalize();
        if (this.directory.toString().contains(";")) throw new IllegalArgumentException("Database path cannot contain ';'.");
        this.url = "jdbc:derby:" + this.directory.toString().replace('\\', '/');
        try {
            Files.createDirectories(this.directory.getParent());
            Class.forName("org.apache.derby.jdbc.EmbeddedDriver");
            try (Connection connection = DriverManager.getConnection(url + ";create=true")) {
                initialise(connection);
            }
        } catch (SQLException | ClassNotFoundException e) {
            throw new IOException("Cannot open embedded Derby database: " + this.directory, e);
        }
    }

    private Connection open() throws SQLException { return DriverManager.getConnection(url); }

    private static void initialise(Connection connection) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        createIfMissing(meta, connection, "MEMBERS", "CREATE TABLE MEMBERS (ID VARCHAR(16) PRIMARY KEY, NAME VARCHAR(160) NOT NULL, CONTACT VARCHAR(160) NOT NULL)");
        createIfMissing(meta, connection, "BOOK_COPIES", "CREATE TABLE BOOK_COPIES (ID VARCHAR(16) PRIMARY KEY, TITLE VARCHAR(200) NOT NULL, AUTHOR VARCHAR(160) NOT NULL)");
        createIfMissing(meta, connection, "LOANS", "CREATE TABLE LOANS (ID VARCHAR(16) PRIMARY KEY, MEMBER_ID VARCHAR(16) NOT NULL REFERENCES MEMBERS(ID), COPY_ID VARCHAR(16) NOT NULL REFERENCES BOOK_COPIES(ID), BORROWED_ON DATE NOT NULL, DUE_DATE DATE NOT NULL, RETURNED_ON DATE)");
        createIfMissing(meta, connection, "RETIRED_IDS",
                "CREATE TABLE RETIRED_IDS (KIND CHAR(1) NOT NULL, ID VARCHAR(16) NOT NULL, PRIMARY KEY (KIND, ID))");
    }

    private static void createIfMissing(DatabaseMetaData meta, Connection connection, String name, String sql) throws SQLException {
        try (ResultSet tables = meta.getTables(null, "APP", name, new String[]{"TABLE"})) {
            if (tables.next()) return;
        }
        try (Statement statement = connection.createStatement()) { statement.executeUpdate(sql); }
    }

    @Override
    protected LibraryState readSnapshot() throws IOException {
        try (Connection connection = open()) { return readState(connection); }
        catch (SQLException e) { throw new IOException("Cannot read embedded database", e); }
    }

    private static LibraryState readState(Connection connection) throws SQLException {
        Map<String,Member> members = new LinkedHashMap<>();
        Map<String,BookCopy> copies = new LinkedHashMap<>();
        Map<String,Loan> loans = new LinkedHashMap<>();
        try (PreparedStatement query = connection.prepareStatement("SELECT ID, NAME, CONTACT FROM MEMBERS ORDER BY ID");
             ResultSet rows = query.executeQuery()) {
            while (rows.next()) members.put(rows.getString(1), member(rows));
        }
        try (PreparedStatement query = connection.prepareStatement("SELECT ID, TITLE, AUTHOR FROM BOOK_COPIES ORDER BY ID");
             ResultSet rows = query.executeQuery()) {
            while (rows.next()) copies.put(rows.getString(1), copy(rows));
        }
        try (PreparedStatement query = connection.prepareStatement("SELECT ID, MEMBER_ID, COPY_ID, BORROWED_ON, DUE_DATE, RETURNED_ON FROM LOANS ORDER BY ID");
             ResultSet rows = query.executeQuery()) {
            while (rows.next()) loans.put(rows.getString(1), loan(rows));
        }
        return new LibraryState(1, members, copies, loans);
    }

    @Override
    protected void persistValidated(LibraryState candidate) throws IOException {
        persistValidated(null, candidate);
    }

    @Override
    protected void persistValidated(LibraryState expected, LibraryState candidate) throws IOException {
        try (Connection connection = open()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            connection.setAutoCommit(false);
            try {
                LibraryState current = readState(connection);
                current.validate();
                if (expected != null && !current.equals(expected)) {
                    throw new IOException("The library data has changed. Reopen the app before trying again.");
                }
                checkNoRemoval(current.loans(), candidate.loans());
                if (expected == null) {
                    checkNoRemoval(current.members(), candidate.members());
                    checkNoRemoval(current.copies(), candidate.copies());
                } else {
                    deleteRemoved(connection, "M", "DELETE FROM MEMBERS WHERE ID = ?",
                            current.members().keySet(), candidate.members().keySet());
                    deleteRemoved(connection, "B", "DELETE FROM BOOK_COPIES WHERE ID = ?",
                            current.copies().keySet(), candidate.copies().keySet());
                }
                for (Member member : candidate.members().values()) {
                    Member previous = current.members().get(member.id());
                    if (previous == null) insertMember(connection, member);
                    else if (!previous.equals(member)) updateMember(connection, previous, member);
                }
                for (BookCopy copy : candidate.copies().values()) {
                    BookCopy previous = current.copies().get(copy.id());
                    if (previous == null) insertCopy(connection, copy);
                    else if (!previous.equals(copy)) throw new IOException("Changing an existing book copy is not supported.");
                }
                for (Loan loan : candidate.loans().values()) {
                    Loan previous = current.loans().get(loan.id());
                    if (previous == null) insertLoan(connection, loan);
                    else if (!previous.equals(loan)) updateReturnedLoan(connection, previous, loan);
                }
                connection.commit();
            } catch (Exception e) {
                try { connection.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                if (e instanceof IOException io) throw io;
                throw new IOException("Database transaction was rolled back", e);
            }
        } catch (SQLException e) { throw new IOException("Cannot save embedded database", e); }
    }

    private static <T> void checkNoRemoval(Map<String,T> old, Map<String,T> next) throws IOException {
        if (!next.keySet().containsAll(old.keySet())) throw new IOException("Stale snapshot or unsupported deletion.");
    }

    private static void deleteRemoved(Connection db, String kind, String deleteSql,
                                      Set<String> existing, Set<String> remaining) throws SQLException {
        for (String id : existing) {
            if (remaining.contains(id)) {
                continue;
            }
            try (PreparedStatement retire = db.prepareStatement("INSERT INTO RETIRED_IDS (KIND, ID) VALUES (?, ?)");
                 PreparedStatement delete = db.prepareStatement(deleteSql)) {
                retire.setString(1, kind);
                retire.setString(2, id);
                retire.executeUpdate();
                delete.setString(1, id);
                if (delete.executeUpdate() != 1) {
                    throw new SQLException("The record to delete no longer exists: " + id);
                }
            }
        }
    }

    @Override
    public Set<String> retiredIds(String kind) throws IOException {
        try (Connection db = open();
             PreparedStatement query = db.prepareStatement("SELECT ID FROM RETIRED_IDS WHERE KIND = ?")) {
            query.setString(1, kind);
            try (ResultSet rows = query.executeQuery()) {
                Set<String> ids = new HashSet<>();
                while (rows.next()) {
                    ids.add(rows.getString(1));
                }
                return ids;
            }
        } catch (SQLException e) {
            throw new IOException("Cannot read retired library IDs", e);
        }
    }

    boolean canSeedDemo() throws IOException {
        if (!load().equals(LibraryState.empty())) {
            return false;
        }
        try (Connection db = open();
             Statement query = db.createStatement();
             ResultSet rows = query.executeQuery("SELECT ID FROM RETIRED_IDS FETCH FIRST ROW ONLY")) {
            return !rows.next();
        } catch (SQLException e) {
            throw new IOException("Cannot check whether the demo database is new", e);
        }
    }

    private static void requireUnusedId(Connection db, String kind, String id) throws SQLException {
        try (PreparedStatement query = db.prepareStatement("SELECT ID FROM RETIRED_IDS WHERE KIND = ? AND ID = ?")) {
            query.setString(1, kind);
            query.setString(2, id);
            try (ResultSet rows = query.executeQuery()) {
                if (rows.next()) {
                    throw new SQLException("A deleted record ID cannot be reused: " + id);
                }
            }
        }
    }

    private static void insertMember(Connection db, Member member) throws SQLException {
        requireUnusedId(db, "M", member.id());
        try (PreparedStatement q = db.prepareStatement("INSERT INTO MEMBERS (ID, NAME, CONTACT) VALUES (?, ?, ?)")) {
            q.setString(1, member.id());q.setString(2,member.name());q.setString(3,member.contact());q.executeUpdate();
        }
    }
    private static void updateMember(Connection db, Member before, Member after) throws SQLException, IOException {
        if (!before.name().equals(after.name())) throw new IOException("Changing a member name is not supported.");
        try (PreparedStatement q = db.prepareStatement("UPDATE MEMBERS SET CONTACT=? WHERE ID=?")) {
            q.setString(1,after.contact());q.setString(2,after.id());if(q.executeUpdate()!=1)throw new SQLException("Member vanished");
        }
    }
    private static void insertCopy(Connection db, BookCopy copy) throws SQLException {
        requireUnusedId(db, "B", copy.id());
        try (PreparedStatement q = db.prepareStatement("INSERT INTO BOOK_COPIES (ID, TITLE, AUTHOR) VALUES (?, ?, ?)")) {
            q.setString(1,copy.id());q.setString(2,copy.title());q.setString(3,copy.author());q.executeUpdate();
        }
    }
    private static void insertLoan(Connection db, Loan loan) throws SQLException {
        try (PreparedStatement q = db.prepareStatement("INSERT INTO LOANS (ID, MEMBER_ID, COPY_ID, BORROWED_ON, DUE_DATE, RETURNED_ON) VALUES (?, ?, ?, ?, ?, ?)")) {
            q.setString(1,loan.id());q.setString(2,loan.memberId());q.setString(3,loan.copyId());
            q.setDate(4,Date.valueOf(loan.borrowedOn()));q.setDate(5,Date.valueOf(loan.dueDate()));
            q.setDate(6,loan.returnedOn()==null?null:Date.valueOf(loan.returnedOn()));q.executeUpdate();
        }
    }
    private static void updateReturnedLoan(Connection db, Loan before, Loan after) throws SQLException, IOException {
        if (!before.isActive() || after.isActive() || !before.id().equals(after.id())
                || !before.memberId().equals(after.memberId()) || !before.copyId().equals(after.copyId())
                || !before.borrowedOn().equals(after.borrowedOn()) || !before.dueDate().equals(after.dueDate())) {
            throw new IOException("Only closing an active loan is supported.");
        }
        try (PreparedStatement q = db.prepareStatement("UPDATE LOANS SET RETURNED_ON=? WHERE ID=? AND RETURNED_ON IS NULL")) {
            q.setDate(1,Date.valueOf(after.returnedOn()));q.setString(2,after.id());if(q.executeUpdate()!=1)throw new SQLException("Active loan vanished");
        }
    }

    public List<Member> listMembers() throws IOException {
        try (Connection db=open(); PreparedStatement q=db.prepareStatement("SELECT ID, NAME, CONTACT FROM MEMBERS ORDER BY ID"); ResultSet r=q.executeQuery()) {
            List<Member> result=new ArrayList<>();while(r.next())result.add(member(r));return result;
        } catch(SQLException e){throw new IOException("Cannot list members",e);}
    }
    public List<BookCopy> searchCopies(String term) throws IOException {
        String pattern="%"+Objects.requireNonNull(term).strip().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        String sql="SELECT ID, TITLE, AUTHOR FROM BOOK_COPIES WHERE LOWER(ID) LIKE ? ESCAPE '!' OR LOWER(TITLE) LIKE ? ESCAPE '!' OR LOWER(AUTHOR) LIKE ? ESCAPE '!' ORDER BY ID";
        try(Connection db=open();PreparedStatement q=db.prepareStatement(sql)){
            for(int i=1;i<=3;i++)q.setString(i,pattern);
            try(ResultSet r=q.executeQuery()){List<BookCopy> result=new ArrayList<>();while(r.next())result.add(copy(r));return result;}
        }catch(SQLException e){throw new IOException("Cannot search copies",e);}
    }
    public List<Loan> loansForMember(String memberId) throws IOException {
        try(Connection db=open();PreparedStatement q=db.prepareStatement("SELECT ID, MEMBER_ID, COPY_ID, BORROWED_ON, DUE_DATE, RETURNED_ON FROM LOANS WHERE MEMBER_ID=? ORDER BY ID")){
            q.setString(1,Inputs.id(memberId));
            try(ResultSet r=q.executeQuery()){List<Loan> result=new ArrayList<>();while(r.next())result.add(loan(r));return result;}
        }catch(SQLException e){throw new IOException("Cannot read member loans",e);}
    }
    public List<Loan> overdueLoans(LocalDate today) throws IOException {
        try(Connection db=open();PreparedStatement q=db.prepareStatement("SELECT ID, MEMBER_ID, COPY_ID, BORROWED_ON, DUE_DATE, RETURNED_ON FROM LOANS WHERE RETURNED_ON IS NULL AND DUE_DATE<? ORDER BY DUE_DATE, ID")){
            q.setDate(1,Date.valueOf(today));
            try(ResultSet r=q.executeQuery()){List<Loan> result=new ArrayList<>();while(r.next())result.add(loan(r));return result;}
        }catch(SQLException e){throw new IOException("Cannot read overdue loans",e);}
    }
    private static Member member(ResultSet row) throws SQLException {return new Member(row.getString(1),row.getString(2),row.getString(3));}
    private static BookCopy copy(ResultSet row) throws SQLException {return new BookCopy(row.getString(1),row.getString(2),row.getString(3));}
    private static Loan loan(ResultSet row) throws SQLException {
        Date returned=row.getDate(6);
        return new Loan(row.getString(1),row.getString(2),row.getString(3),row.getDate(4).toLocalDate(),row.getDate(5).toLocalDate(),returned==null?null:returned.toLocalDate());
    }
    public Path directory(){return directory;}
}

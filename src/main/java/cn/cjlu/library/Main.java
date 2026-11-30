package cn.cjlu.library;

import java.io.IOException;
import java.io.PrintWriter;
import java.awt.GraphicsEnvironment;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Scanner;
import javax.swing.SwingUtilities;
import java.lang.reflect.InvocationTargetException;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        int result = run(args, new Scanner(System.in, StandardCharsets.UTF_8), out);
        if (result != 0) System.exit(result);
    }

    static int run(String[] args, Scanner input, PrintWriter output) {
        try {
            boolean demo = false;
            boolean explicitGui = false;
            boolean cui = false;
            boolean checkDatabase = false;
            Path path = null;
            Path database = null;
            for (String arg : args) {
                if (arg.equals("--help")) {
                    output.println("Usage: java -jar target/campus-library.jar [--demo] [--db=path]");
                    output.println("       java -jar target/campus-library.jar --check-db [--db=path]");
                    output.println("       java -jar target/campus-library.jar --cui [--demo] [--data=path]");
                    output.println("The default Swing interface uses embedded Derby in data/campus-library-db.");
                    output.flush();
                    return 0;
                } else if (arg.equals("--demo")) {
                    demo = true;
                } else if (arg.equals("--gui")) {
                    explicitGui = true;
                } else if (arg.equals("--cui")) {
                    cui = true;
                } else if (arg.equals("--check-db")) {
                    checkDatabase = true;
                } else if (arg.startsWith("--data=") && arg.length() > 7) {
                    path = Path.of(arg.substring(7));
                } else if (arg.startsWith("--db=") && arg.length() > 5) {
                    database = Path.of(arg.substring(5));
                } else {
                    throw new IllegalArgumentException("Unknown option: " + arg);
                }
            }
            if ((cui && (explicitGui || checkDatabase)) || (explicitGui && checkDatabase)) {
                throw new IllegalArgumentException("Choose one of --gui, --cui or --check-db.");
            }
            if (!cui) {
                if (path != null) throw new IllegalArgumentException("--data is for --cui. Use --db for Derby.");
                if (!checkDatabase && GraphicsEnvironment.isHeadless()) {
                    throw new IllegalArgumentException("GUI requires a desktop display.");
                }
                if (database == null) database = Path.of("data", demo ? "demo-library-db" : "campus-library-db");
                DerbyLibraryStore db = new DerbyLibraryStore(database);
                if (demo && db.canSeedDemo()) {
                    db.save(LibraryState.empty(), demoState());
                }
                LibraryService service = new LibraryService(db, Clock.systemDefaultZone());
                if (checkDatabase) {
                    output.println("Derby ready: members=" + db.listMembers().size() + ", copies=" + db.searchCopies("").size()
                            + ", loans=" + service.snapshot().loans().size());
                    output.flush();
                    return 0;
                }
                LibraryDeskController controller = new LibraryDeskController(service, db);
                SwingUtilities.invokeAndWait(() -> new LibraryGui(controller).show());
                return 0;
            }
            if (database != null) throw new IllegalArgumentException("--cui uses --data to select a JSON file.");
            if (path == null) path = Path.of("data", demo ? "demo-library.json" : "library.json");
            JsonFileStore store = new JsonFileStore(path);
            // Seed only a missing demo file. Existing files, including corrupt ones, are never reset.
            if (demo && Files.notExists(path)) store.save(demoState());
            LibraryService service = new LibraryService(store, Clock.systemDefaultZone());
            output.println("数据文件 / Data file: " + path.toAbsolutePath().normalize());
            new ConsoleUI(service, input, output).run();
            return 0;
        } catch (IOException | IllegalArgumentException | InterruptedException | InvocationTargetException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            output.println("启动失败 / Startup failed: " + e.getMessage());
            output.println("请检查路径或从备份恢复数据 / Check the path or restore a known-good backup.");
            output.flush();
            return 1;
        }
    }

    private static LibraryState demoState() {
        LibraryState state = LibraryState.empty()
                .withMember(new Member("M0001", "Demo Reader A", "reader.a@example.com"))
                .withMember(new Member("M0002", "Demo Reader B", "reader.b@example.com"));
        String[][] books = {{"Java Basics", "Demo Author A"}, {"Java Basics", "Demo Author A"},
                {"Data Structures", "Demo Author B"}, {"Software Design", "Demo Author C"},
                {"Database Fundamentals", "Demo Author D"}, {"计算机网络", "示例作者"}};
        for (int i = 0; i < books.length; i++) {
            state = state.withCopy(new BookCopy("B000" + (i + 1), books[i][0], books[i][1]));
        }
        return state;
    }
}

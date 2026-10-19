package cn.cjlu.library;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Scanner;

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
            Path path = null;
            for (String arg : args) {
                if (arg.equals("--help")) {
                    output.println("Usage: java -jar target/campus-library.jar [--demo] [--data=path]");
                    output.println("Default data: data/library.json; --demo uses data/demo-library.json.");
                    output.flush();
                    return 0;
                } else if (arg.equals("--demo")) {
                    demo = true;
                } else if (arg.startsWith("--data=") && arg.length() > 7) {
                    path = Path.of(arg.substring(7));
                } else {
                    throw new IllegalArgumentException("Unknown option: " + arg);
                }
            }
            if (path == null) path = Path.of("data", demo ? "demo-library.json" : "library.json");
            JsonFileStore store = new JsonFileStore(path);
            // Seed only a missing demo file. Existing files, including corrupt ones, are never reset.
            if (demo && Files.notExists(path)) store.save(demoState());
            LibraryService service = new LibraryService(store, Clock.systemDefaultZone());
            output.println("数据文件 / Data file: " + path.toAbsolutePath().normalize());
            new ConsoleUI(service, input, output).run();
            return 0;
        } catch (IOException | IllegalArgumentException e) {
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

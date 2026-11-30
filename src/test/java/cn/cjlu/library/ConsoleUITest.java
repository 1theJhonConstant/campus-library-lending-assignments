package cn.cjlu.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleUITest {
    @TempDir Path directory;

    @Test
    void completeMenuFlowHandlesErrorsAndPreservesHistory() throws IOException {
        var service = new LibraryService(new LibraryServiceTest.MemoryStore(), LibraryServiceTest.CLOCK);
        String commands = """
                invalid
                1
                Demo Reader
                reader@example.com
                2
                Java Basics
                Demo Author
                3
                Java
                4
                M0001
                B0001
                4
                M0001
                B0001
                6
                M0001
                5
                L0001
                7
                8
                9
                0
                """;
        StringWriter buffer = new StringWriter();
        new ConsoleUI(service, new Scanner(commands), new PrintWriter(buffer)).run();
        String output = buffer.toString();
        assertTrue(output.contains("Enter a choice from 0 to 9"));
        assertTrue(output.contains("Borrowed: L0001"));
        assertTrue(output.contains("already on loan"));
        assertTrue(output.contains("Returned: L0001"));
        assertTrue(output.contains("Goodbye"));
        assertEquals(1, service.snapshot().loans().size());
        assertTrue(service.isAvailable("B0001"));
    }

    @Test
    void endOfInputDuringAFormDoesNotPartlyRegisterAMember() throws IOException {
        var service = new LibraryService(new LibraryServiceTest.MemoryStore(), LibraryServiceTest.CLOCK);
        StringWriter buffer = new StringWriter();
        new ConsoleUI(service, new Scanner("1\nA name\n"), new PrintWriter(buffer)).run();
        assertTrue(service.snapshot().members().isEmpty());
        assertTrue(buffer.toString().contains("End of input"));
    }

    @Test
    void cancellationReturnsToMenuWithoutSavingPartialMember() throws IOException {
        var service = new LibraryService(new LibraryServiceTest.MemoryStore(), LibraryServiceTest.CLOCK);
        StringWriter buffer = new StringWriter();
        new ConsoleUI(service, new Scanner("1\nA name\n/cancel\n9\n/exit\n"), new PrintWriter(buffer)).run();
        assertTrue(service.snapshot().members().isEmpty());
        assertTrue(buffer.toString().contains("Action cancelled"));
        assertTrue(buffer.toString().contains("Goodbye"));
    }

    @Test
    void corruptStartupReturnsFailureWithoutShowingMenuOrOverwritingFile() throws IOException {
        Path file = directory.resolve("broken.json");
        Files.writeString(file, "not json");
        StringWriter buffer = new StringWriter();
        int status = Main.run(new String[]{"--cui", "--demo", "--data=" + file}, new Scanner("0\n"), new PrintWriter(buffer));
        assertEquals(1, status);
        assertTrue(buffer.toString().contains("Startup failed"));
        assertFalse(buffer.toString().contains("Choice:"));
        assertEquals("not json", Files.readString(file));
    }

    @Test
    void demoInitialisesOnceAndDoesNotResetExistingLoans() throws IOException {
        Path file = directory.resolve("demo.json");
        String[] args = {"--cui", "--demo", "--data=" + file};
        assertEquals(0, Main.run(args, new Scanner("4\nM0001\nB0001\n0\n"), new PrintWriter(new StringWriter())));
        LibraryState first = new JsonFileStore(file).load();
        assertEquals(2, first.members().size());
        assertEquals(6, first.copies().size());
        assertEquals(1, first.loans().size());
        assertEquals(0, Main.run(args, new Scanner("0\n"), new PrintWriter(new StringWriter())));
        assertEquals(first, new JsonFileStore(file).load());
    }

    @Test
    void unknownOptionFailsAndHelpDoesNotCreateData() {
        assertEquals(1, Main.run(new String[]{"--unknown"}, new Scanner(""), new PrintWriter(new StringWriter())));
        assertEquals(0, Main.run(new String[]{"--help"}, new Scanner(""), new PrintWriter(new StringWriter())));
    }
}

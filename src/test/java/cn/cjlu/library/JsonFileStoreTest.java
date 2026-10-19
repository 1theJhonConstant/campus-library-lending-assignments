package cn.cjlu.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonFileStoreTest {
    @TempDir Path directory;

    @Test
    void missingFileStartsEmptyWithoutCreatingAFile() throws IOException {
        Path file = directory.resolve("library.json");
        assertEquals(LibraryState.empty(), new JsonFileStore(file).load());
        assertFalse(Files.exists(file));
    }

    @Test
    void savesUtf8DatesAndRestoresAllRelationsAfterRestart() throws IOException {
        Path file = directory.resolve("nested/library.json");
        LibraryService first = new LibraryService(new JsonFileStore(file), LibraryServiceTest.CLOCK);
        Member member = first.registerMember("张同学", "reader@example.com");
        BookCopy copy = first.addCopy("计算机网络", "示例作者");
        Loan loan = first.borrow(member.id(), copy.id());
        LibraryService second = new LibraryService(new JsonFileStore(file), LibraryServiceTest.CLOCK);
        assertEquals(first.snapshot(), second.snapshot());
        assertFalse(second.isAvailable(copy.id()));
        second.returnLoan(loan.id());
        LibraryService third = new LibraryService(new JsonFileStore(file), LibraryServiceTest.CLOCK);
        assertTrue(third.isAvailable(copy.id()));
        assertEquals(1, third.loansFor(member.id()).size());
        String json = Files.readString(file);
        assertTrue(json.contains("计算机网络"));
        assertTrue(json.contains("2026-10-31"));
        assertFalse(json.contains("\"active\""));
        try (var files = Files.list(file.getParent())) { assertEquals(1, files.count()); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{broken", "null", "{}",
            "{\"schemaVersion\":99,\"members\":{},\"copies\":{},\"loans\":{}}",
            "{\"schemaVersion\":1,\"members\":{},\"copies\":{},\"loans\":{}} {}",
            "{\"schemaVersion\":1,\"members\":{},\"members\":{},\"copies\":{},\"loans\":{}}"})
    void corruptSnapshotsAreRejectedAndRetained(String data) throws IOException {
        Path file = directory.resolve("broken.json");
        Files.writeString(file, data);
        assertThrows(IOException.class, () -> new JsonFileStore(file).load());
        assertEquals(data, Files.readString(file));
    }

    @Test
    void danglingLoanReferenceIsRejectedOnLoad() throws IOException {
        Path file = directory.resolve("dangling.json");
        Files.writeString(file, """
                {"schemaVersion":1,"members":{},"copies":{},"loans":{
                  "L0001":{"id":"L0001","memberId":"M0001","copyId":"B0001",
                    "borrowedOn":"2026-10-17","dueDate":"2026-10-31","returnedOn":null}}}
                """);
        String original = Files.readString(file);
        assertThrows(IOException.class, () -> new JsonFileStore(file).load());
        assertEquals(original, Files.readString(file));
    }

    @Test
    void invalidCandidateCannotReplaceExistingSnapshot() throws IOException {
        Path file = directory.resolve("library.json");
        JsonFileStore store = new JsonFileStore(file);
        store.save(LibraryState.empty());
        byte[] before = Files.readAllBytes(file);
        Loan dangling = new Loan("L1", "M1", "B1", LocalDate.of(2026, 10, 17),
                LocalDate.of(2026, 10, 31), null);
        assertThrows(IllegalArgumentException.class, () -> store.save(
                new LibraryState(1, Map.of(), Map.of(), Map.of("L1", dangling))));
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    @Test
    void blockedParentPathRaisesAnErrorWithoutReplacingIt() throws IOException {
        Path blocked = directory.resolve("not-a-directory");
        Files.writeString(blocked, "retain me");
        JsonFileStore store = new JsonFileStore(blocked.resolve("library.json"));
        assertThrows(IOException.class, () -> store.save(LibraryState.empty()));
        assertEquals("retain me", Files.readString(blocked));
    }
}

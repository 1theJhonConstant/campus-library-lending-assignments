package cn.cjlu.library;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Stores one complete UTF-8 JSON snapshot for a single application instance. */
public final class JsonFileStore implements DataStore {
    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private final Path path;
    private final JsonMapper mapper = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    public JsonFileStore(Path path) { this.path = path.toAbsolutePath().normalize(); }

    @Override
    public LibraryState load() throws IOException {
        if (Files.notExists(path)) return LibraryState.empty();
        if (Files.size(path) > MAX_BYTES) throw new IOException("Data file exceeds the 5 MB limit.");
        try {
            LibraryState loaded = mapper.readValue(path.toFile(), LibraryState.class);
            if (loaded == null) throw new IllegalArgumentException("Null snapshot");
            loaded.validate();
            return loaded;
        } catch (IOException | RuntimeException e) {
            throw new IOException("无法读取数据，原文件已保留 / Cannot load data; original file retained: " + path, e);
        }
    }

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
}

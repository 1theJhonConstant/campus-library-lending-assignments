package cn.cjlu.library;

import java.io.IOException;
import java.util.Objects;

/** Shared persistence contract: validate loaded and candidate snapshots for both storage formats. */
public abstract class AbstractLibraryStore implements DataStore {
    private final String location;

    protected AbstractLibraryStore(String location) {
        this.location = Objects.requireNonNull(location);
    }

    @Override
    public final LibraryState load() throws IOException {
        try {
            LibraryState state = Objects.requireNonNull(readSnapshot(), "Null snapshot");
            state.validate();
            return state;
        } catch (IOException | RuntimeException e) {
            throw new IOException("Cannot load data; original retained: " + location, e);
        }
    }

    @Override
    public final void save(LibraryState state) throws IOException {
        Objects.requireNonNull(state, "state").validate();
        persistValidated(state);
    }

    @Override
    public final void save(LibraryState expected, LibraryState state) throws IOException {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(state, "state").validate();
        persistValidated(expected, state);
    }

    protected void persistValidated(LibraryState expected, LibraryState state) throws IOException {
        persistValidated(state);
    }

    protected abstract LibraryState readSnapshot() throws IOException;
    protected abstract void persistValidated(LibraryState state) throws IOException;
}

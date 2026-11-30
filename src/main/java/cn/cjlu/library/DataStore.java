package cn.cjlu.library;

import java.io.IOException;

public interface DataStore {
    LibraryState load() throws IOException;
    void save(LibraryState state) throws IOException;

    /** Stores that support competing sessions can check the version used to prepare the write. */
    default void save(LibraryState expected, LibraryState state) throws IOException {
        save(state);
    }
}

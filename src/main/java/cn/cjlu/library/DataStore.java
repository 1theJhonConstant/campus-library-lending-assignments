package cn.cjlu.library;

import java.io.IOException;
import java.util.Set;

public interface DataStore {
    LibraryState load() throws IOException;
    void save(LibraryState state) throws IOException;

    /** Stores that support competing sessions can check the version used to prepare the write. */
    default void save(LibraryState expected, LibraryState state) throws IOException {
        save(state);
    }

    /** Derby keeps deleted member and copy IDs reserved across restarts. */
    default Set<String> retiredIds(String kind) throws IOException {
        return Set.of();
    }
}

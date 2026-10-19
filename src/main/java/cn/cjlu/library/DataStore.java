package cn.cjlu.library;

import java.io.IOException;

public interface DataStore {
    LibraryState load() throws IOException;
    void save(LibraryState state) throws IOException;
}

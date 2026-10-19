package cn.cjlu.library;

/** One physical copy. Several copies may share a title and author. */
public record BookCopy(String id, String title, String author) {
    public BookCopy {
        id = Inputs.id(id);
        title = Inputs.required(title, "书名 / Title", 160);
        author = Inputs.required(author, "作者 / Author", 120);
    }
}

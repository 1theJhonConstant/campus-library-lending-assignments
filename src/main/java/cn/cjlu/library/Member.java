package cn.cjlu.library;

public record Member(String id, String name, String contact) {
    public Member {
        id = Inputs.id(id);
        name = Inputs.required(name, "姓名 / Name", 80);
        contact = Inputs.required(contact, "联系方式 / Contact", 120);
    }
}

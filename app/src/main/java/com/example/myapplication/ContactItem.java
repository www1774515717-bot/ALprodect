package com.example.myapplication;

/**
 * 联系人数据模型
 */
public class ContactItem {
    private final String name;
    private final String phone;

    public ContactItem(String name, String phone) {
        this.name  = name != null ? name.trim() : "未知姓名";
        this.phone = phone != null ? phone.trim() : "";
    }

    public String getName()  { return name; }
    public String getPhone() { return phone; }

    /**
     * 取姓名首个非空字符作为头像字母（中文取第一个字，英文取首字母大写）
     */
    public String getAvatarLetter() {
        if (name.isEmpty()) return "?";
        return String.valueOf(name.charAt(0)).toUpperCase();
    }
}

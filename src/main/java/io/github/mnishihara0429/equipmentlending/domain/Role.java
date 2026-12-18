package io.github.mnishihara0429.equipmentlending.domain;

/**
 * ユーザーの権限（users.role）。
 */
public enum Role {
    /** 社員（一般ユーザー） */
    EMPLOYEE("社員"),
    /** 管理者（情報システム部） */
    ADMIN("管理者");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    /** 画面に表示する日本語名 */
    public String getLabel() {
        return label;
    }
}

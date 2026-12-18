package io.github.mnishihara0429.equipmentlending.domain;

/**
 * 変更履歴の操作の種類（change_histories.action）。BR-18、BR-21
 */
public enum ChangeAction {
    CREATE("登録"),
    UPDATE("変更"),
    DELETE("削除"),
    PASSWORD_RESET("パスワード初期化");

    private final String label;

    ChangeAction(String label) {
        this.label = label;
    }

    /** 画面に表示する日本語名 */
    public String getLabel() {
        return label;
    }
}

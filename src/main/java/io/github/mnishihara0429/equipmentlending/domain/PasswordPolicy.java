package io.github.mnishihara0429.equipmentlending.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * パスワードの条件（NF-08）。ルールをここ1か所にまとめ、どの機能からも同じ判定を使う。
 */
public final class PasswordPolicy {

    /** パスワードの最小文字数 */
    public static final int MIN_LENGTH = 8;

    private PasswordPolicy() {
    }

    /**
     * 条件に合わない点をメッセージの一覧で返す。問題がなければ空の一覧。
     *
     * @param password 新しいパスワード
     * @param email    そのユーザーのメールアドレス
     */
    public static List<String> violations(String password, String email) {
        List<String> messages = new ArrayList<>();
        if (password == null || password.length() < MIN_LENGTH) {
            messages.add("パスワードは" + MIN_LENGTH + "文字以上にしてください");
        }
        if (password != null && email != null && password.equalsIgnoreCase(email)) {
            messages.add("メールアドレスと同じパスワードは使えません");
        }
        return messages;
    }
}

package io.github.mnishihara0429.equipmentlending.domain;

/**
 * ログインの結果（login_histories.result）。NF-63
 */
public enum LoginResult {
    /** 成功 */
    SUCCESS,
    /** 失敗（パスワード違い・存在しないメールアドレス・無効のユーザー） */
    FAILURE,
    /** ロック中のため拒否（NF-07） */
    LOCKED
}

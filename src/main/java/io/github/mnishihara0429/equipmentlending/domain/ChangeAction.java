package io.github.mnishihara0429.equipmentlending.domain;

/**
 * 変更履歴の操作の種類（change_histories.action）。BR-18、BR-21
 */
public enum ChangeAction {
    CREATE,
    UPDATE,
    DELETE,
    PASSWORD_RESET
}

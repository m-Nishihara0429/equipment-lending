package io.github.mnishihara0429.equipmentlending.service;

import java.time.LocalDateTime;

/**
 * 画面に表示する変更履歴の1行（NF-62）。項目名や値は日本語に直してある。
 *
 * @param operatedAt   操作日時（日本時間）
 * @param operatorName 操作者の氏名。システムによる操作は「システム」
 * @param action       操作（登録・変更など）
 * @param field        項目名（登録では空）
 * @param oldValue     変更前の値
 * @param newValue     変更後の値
 */
public record ChangeHistoryView(LocalDateTime operatedAt, String operatorName, String action,
                                String field, String oldValue, String newValue) {
}

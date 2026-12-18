package io.github.mnishihara0429.equipmentlending.service;

import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import java.util.List;

/**
 * 備品の編集画面（SC-27）に表示する内容をまとめたもの。
 *
 * @param equipment            備品
 * @param lent                 貸出中か（BR-22：修理中・廃棄にできない）
 * @param pendingRequestCount  申請中・承認済の申請の件数（BR-22：案内を表示する）
 * @param histories            変更履歴（新しい順。NF-62）
 */
public record EquipmentEditView(Equipment equipment, boolean lent, int pendingRequestCount,
                                List<ChangeHistoryView> histories) {
}

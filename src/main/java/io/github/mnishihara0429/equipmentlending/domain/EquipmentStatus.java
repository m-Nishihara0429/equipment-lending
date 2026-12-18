package io.github.mnishihara0429.equipmentlending.domain;

/**
 * 備品の状態（equipment.status）。BR-09
 */
public enum EquipmentStatus {
    /** 利用可能 */
    AVAILABLE("利用可能"),
    /** 修理中（申請不可） */
    IN_REPAIR("修理中"),
    /** 廃棄（申請不可） */
    DISPOSED("廃棄");

    private final String label;

    EquipmentStatus(String label) {
        this.label = label;
    }

    /** 画面に表示する日本語名 */
    public String getLabel() {
        return label;
    }
}

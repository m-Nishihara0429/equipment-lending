package io.github.mnishihara0429.equipmentlending.domain;

/**
 * 変更履歴（change_histories.field_name）に記録する、備品の項目（BR-18）。
 * 値は、資産番号・名称・備考はそのまま、カテゴリは「その時点のカテゴリ名」、状態はコード（AVAILABLE など）で記録する。
 * カテゴリを id ではなく名前で残すのは、後で名前が変わっても当時の内容が分かるようにするため。
 */
public enum EquipmentField {
    ASSET_NUMBER("asset_number", "資産番号"),
    NAME("name", "名称"),
    CATEGORY("category", "カテゴリ"),
    STATUS("status", "状態"),
    NOTE("note", "備考");

    private final String fieldName;
    private final String label;

    EquipmentField(String fieldName, String label) {
        this.fieldName = fieldName;
        this.label = label;
    }

    /** change_histories.field_name に入れる値 */
    public String getFieldName() {
        return fieldName;
    }

    /** 画面に表示する日本語名 */
    public String getLabel() {
        return label;
    }

    /** field_name から探す。見つからなければ null */
    public static EquipmentField fromFieldName(String fieldName) {
        for (EquipmentField field : values()) {
            if (field.fieldName.equals(fieldName)) {
                return field;
            }
        }
        return null;
    }

    /** 画面に表示する値に直す（状態はコードを日本語名に） */
    public String toDisplayValue(String value) {
        if (value == null || this != STATUS) {
            return value;
        }
        for (EquipmentStatus status : EquipmentStatus.values()) {
            if (status.name().equals(value)) {
                return status.getLabel();
            }
        }
        return value;
    }
}

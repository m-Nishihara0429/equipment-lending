package io.github.mnishihara0429.equipmentlending.controller;

import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 備品登録・編集画面（SC-27）の入力値。
 */
public class EquipmentForm {

    /**
     * BR-23：英字・数字・ハイフンのみ、20文字以内、英字か数字を1文字以上（ハイフンだけは不可）。
     * 未入力は @NotBlank のエラーだけを出すため、パターンでは空（空白のみ）も通す。
     */
    @NotBlank(message = "資産番号を入力してください")
    @Size(max = 20, message = "資産番号は20文字以内で入力してください")
    @Pattern(regexp = "^\\s*([A-Za-z0-9-]*[A-Za-z0-9][A-Za-z0-9-]*)?\\s*$",
            message = "資産番号は英字・数字・ハイフンで入力してください（ハイフンだけは不可）")
    private String assetNumber;

    @NotBlank(message = "名称を入力してください")
    @Size(max = 100, message = "名称は100文字以内で入力してください")
    private String name;

    @NotNull(message = "カテゴリを選択してください")
    private Long categoryId;

    @NotNull(message = "状態を選択してください")
    private EquipmentStatus status = EquipmentStatus.AVAILABLE;

    @Size(max = 500, message = "備考は500文字以内で入力してください")
    private String note;

    /** 編集画面を開いたときの version（隠し項目。楽観ロック用。U-P5、NF-32）。登録では使わない */
    private Integer version;

    /** 編集画面の初期値として、DB の備品の内容をフォームに写す */
    public static EquipmentForm from(Equipment equipment) {
        EquipmentForm form = new EquipmentForm();
        form.setAssetNumber(equipment.getAssetNumber());
        form.setName(equipment.getName());
        form.setCategoryId(equipment.getCategoryId());
        form.setStatus(equipment.getStatus());
        form.setNote(equipment.getNote());
        form.setVersion(equipment.getVersion());
        return form;
    }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public String getAssetNumber() { return assetNumber; }
    public void setAssetNumber(String assetNumber) { this.assetNumber = assetNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public EquipmentStatus getStatus() { return status; }
    public void setStatus(EquipmentStatus status) { this.status = status; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}

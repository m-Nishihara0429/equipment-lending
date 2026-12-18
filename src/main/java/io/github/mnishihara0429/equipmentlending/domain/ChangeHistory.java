package io.github.mnishihara0429.equipmentlending.domain;

import java.time.OffsetDateTime;

/**
 * 変更履歴（change_histories テーブルの1行）。表示用に、操作者の氏名も一緒に持つ。
 */
public class ChangeHistory {

    private Long id;
    private ChangeAction action;
    private String fieldName;
    private String oldValue;
    private String newValue;
    private OffsetDateTime operatedAt;
    private String operatorName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ChangeAction getAction() { return action; }
    public void setAction(ChangeAction action) { this.action = action; }

    /** 変更した項目（例：status）。登録では null */
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }

    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }

    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }

    public OffsetDateTime getOperatedAt() { return operatedAt; }
    public void setOperatedAt(OffsetDateTime operatedAt) { this.operatedAt = operatedAt; }

    /** 操作者の氏名。システムによる操作では null（DB-2） */
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
}

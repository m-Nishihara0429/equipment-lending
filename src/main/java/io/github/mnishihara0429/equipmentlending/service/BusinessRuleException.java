package io.github.mnishihara0429.equipmentlending.service;

/**
 * 業務ルールに違反したときに投げる例外。
 * コントローラーで受け取り、どの入力項目（field）のエラーかを画面に表示する（NF-22）。
 */
public class BusinessRuleException extends RuntimeException {

    private final String field;

    /**
     * @param field   エラーを表示する入力項目の名前。特定の項目ではない場合は null
     * @param message 画面に表示するメッセージ
     */
    public BusinessRuleException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}

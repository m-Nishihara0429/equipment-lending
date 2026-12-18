package io.github.mnishihara0429.equipmentlending.controller;

import jakarta.validation.constraints.NotBlank;

/**
 * パスワード変更画面（SC-02）の入力値。
 * 未入力チェックはここ（Bean Validation）で、業務ルールのチェックは PasswordChangeService で行う。
 */
public class PasswordChangeForm {

    @NotBlank(message = "現在のパスワードを入力してください")
    private String currentPassword;

    @NotBlank(message = "新しいパスワードを入力してください")
    private String newPassword;

    @NotBlank(message = "確認用のパスワードを入力してください")
    private String confirmPassword;

    public String getCurrentPassword() { return currentPassword; }
    public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }

    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
}

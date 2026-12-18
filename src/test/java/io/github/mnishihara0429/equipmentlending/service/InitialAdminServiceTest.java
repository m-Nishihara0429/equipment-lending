package io.github.mnishihara0429.equipmentlending.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mnishihara0429.equipmentlending.config.InitialAdminProperties.Admin;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 最初の管理者の設定値チェック（InitialAdminService.validate）のテスト。
 * Spring を起動せず、メソッドだけを呼んで確かめる（単体テスト）。
 */
class InitialAdminServiceTest {

    private static final Admin VALID1 = new Admin("admin1@example.com", "管理者1", "password1");
    private static final Admin VALID2 = new Admin("admin2@example.com", "管理者2", "password2");

    @Test
    @DisplayName("正しい設定ならエラーにならない")
    void validSettings() {
        assertThatCode(() -> InitialAdminService.validate(List.of(VALID1, VALID2)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("未設定の項目があると、どの環境変数かを示してエラーになる")
    void missingValues() {
        Admin empty = new Admin(null, " ", null);
        assertThatThrownBy(() -> InitialAdminService.validate(List.of(VALID1, empty)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EQL_INITIAL_ADMIN2_EMAIL")
                .hasMessageContaining("EQL_INITIAL_ADMIN2_NAME")
                .hasMessageContaining("EQL_INITIAL_ADMIN2_PASSWORD");
    }

    @Test
    @DisplayName("パスワードが7文字だとエラー、8文字ならOK（NF-08）")
    void passwordLength() {
        Admin seven = new Admin("admin1@example.com", "管理者1", "1234567");
        assertThatThrownBy(() -> InitialAdminService.validate(List.of(seven, VALID2)))
                .hasMessageContaining("8文字以上");

        Admin eight = new Admin("admin1@example.com", "管理者1", "12345678");
        assertThatCode(() -> InitialAdminService.validate(List.of(eight, VALID2)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("パスワードがメールアドレスと同じだとエラー（NF-08）")
    void passwordSameAsEmail() {
        Admin same = new Admin("admin1@example.com", "管理者1", "admin1@example.com");
        assertThatThrownBy(() -> InitialAdminService.validate(List.of(same, VALID2)))
                .hasMessageContaining("メールアドレスと同じ");
    }

    @Test
    @DisplayName("2名のメールアドレスが同じだとエラー（BR-17）")
    void sameEmail() {
        Admin sameEmail = new Admin("admin1@example.com", "管理者2", "password2");
        assertThatThrownBy(() -> InitialAdminService.validate(List.of(VALID1, sameEmail)))
                .hasMessageContaining("別のメールアドレス");
    }
}

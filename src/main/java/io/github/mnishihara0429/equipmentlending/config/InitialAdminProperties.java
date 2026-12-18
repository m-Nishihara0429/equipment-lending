package io.github.mnishihara0429.equipmentlending.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 最初の管理者2名の設定（application.properties の app.initial-admin.*）。
 * 値は環境変数 EQL_INITIAL_ADMIN1_* / EQL_INITIAL_ADMIN2_* から読む（NF-52：パスワードをソースに書かない）。
 */
@ConfigurationProperties(prefix = "app.initial-admin")
public record InitialAdminProperties(Admin admin1, Admin admin2) {

    /** 管理者1名分の設定 */
    public record Admin(String email, String name, String password) {
    }
}

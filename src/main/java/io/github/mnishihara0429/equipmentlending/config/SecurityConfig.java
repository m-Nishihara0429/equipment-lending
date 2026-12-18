package io.github.mnishihara0429.equipmentlending.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Spring Security の設定。
 * ログイン画面・URLごとの権限は、ログイン機能（F-01）の実装時にここへ追加する。
 */
@Configuration
public class SecurityConfig {

    /**
     * パスワードのハッシュ化に BCrypt を使う（NF-01）。
     * BCrypt は同じパスワードでも毎回違うハッシュ値になり（ソルト）、計算に時間がかかるため総当たりに強い。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

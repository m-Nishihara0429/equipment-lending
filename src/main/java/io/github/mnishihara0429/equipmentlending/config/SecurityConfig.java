package io.github.mnishihara0429.equipmentlending.config;

import io.github.mnishihara0429.equipmentlending.security.PasswordChangeRequiredFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

/**
 * Spring Security の設定（ログイン・ログアウト・URLごとの権限）。
 * URL と権限の対応は docs/04_url_design.md に合わせる。
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // URL ごとのアクセス制限（上から順に判定される）
            .authorizeHttpRequests(auth -> auth
                // ログイン画面・CSS などは、ログインしていなくても見られる
                .requestMatchers("/login", "/css/**", "/js/**", "/images/**", "/error").permitAll()
                // 管理者向けの URL はすべて /admin から始め、管理者だけに許可する（U-P3、NF-03）
                .requestMatchers("/admin/**").hasRole("ADMIN")
                // それ以外はログインが必要（NF-02）
                .anyRequest().authenticated())
            // ログイン（F-01、U-01、U-02）
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email")          // 入力欄の name。既定の "username" から変更
                .defaultSuccessUrl("/", true)        // ログイン後は "/" で権限に応じて振り分ける（U-03）
                .failureUrl("/login?error")
                .permitAll())
            // ログアウト（F-02、U-04）。POST のみ受け付ける（U-P1）
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll())
            // パスワード変更が必要なユーザーは、変更画面以外へ進めない（BR-21）。
            // 権限チェック（AuthorizationFilter）の後に置く
            .addFilterAfter(new PasswordChangeRequiredFilter(), AuthorizationFilter.class);
        // CSRF 対策（NF-05）は Spring Security の既定で有効。
        // ログイン時のセッションID再発行（NF-09）も既定で行われる。
        return http.build();
    }

    /**
     * パスワードのハッシュ化に BCrypt を使う（NF-01）。
     * BCrypt は同じパスワードでも毎回違うハッシュ値になり（ソルト）、計算に時間がかかるため総当たりに強い。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

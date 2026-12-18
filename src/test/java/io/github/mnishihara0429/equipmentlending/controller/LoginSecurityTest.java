package io.github.mnishihara0429.equipmentlending.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import io.github.mnishihara0429.equipmentlending.service.LoginAttemptService;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * ログイン・ログアウト・URL ごとの権限のテスト（F-01、F-02、NF-02、NF-03、NF-05、NF-07）。
 * MockMvc はサーバーを起動せずに、ブラウザからのリクエストを模擬して送る仕組み。
 * ユーザーの検索（UserDetailsService）はテスト用の偽物（モック）に差し替え、DB のデータに左右されないようにする。
 */
@SpringBootTest
@AutoConfigureMockMvc
class LoginSecurityTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @MockitoBean
    UserDetailsService userDetailsService;

    // ログインの後処理（失敗回数・履歴の記録）もモックにし、DB に書き込まないようにする
    @MockitoBean
    LoginAttemptService loginAttemptService;

    private LoginUser loginUser(Role role, boolean enabled) {
        return loginUser(role, enabled, null);
    }

    private LoginUser loginUser(Role role, boolean enabled, OffsetDateTime lockedUntil) {
        User user = new User();
        user.setId(role == Role.ADMIN ? 1L : 2L);
        user.setEmail(role == Role.ADMIN ? "admin@example.com" : "employee@example.com");
        user.setName(role == Role.ADMIN ? "管理者" : "社員");
        user.setPasswordHash(passwordEncoder.encode("password1"));
        user.setRole(role);
        user.setEnabled(enabled);
        user.setLockedUntil(lockedUntil);
        return new LoginUser(user);
    }

    // ---- ログイン画面・未ログイン時 ----

    @Test
    @DisplayName("ログインしていないと、ログイン画面へリダイレクトされる（NF-02）")
    void redirectToLoginWhenNotAuthenticated() throws Exception {
        mockMvc.perform(get("/equipment"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("ログイン画面はログインしていなくても表示できる")
    void loginPageIsPublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ログイン")));
    }

    // ---- ログイン ----

    @Test
    @DisplayName("正しいメールアドレスとパスワードでログインでき、/ へ移動する（F-01）")
    void loginSuccess() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString())).willReturn(loginUser(Role.EMPLOYEE, true));

        mockMvc.perform(formLogin("/login").userParameter("email").user("employee@example.com").password("password1"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated());

        // 成功を記録する（NF-63）
        verify(loginAttemptService).recordSuccess(eq(2L), eq("employee@example.com"), anyString());
    }

    // ---- ロック（NF-07） ----

    @Test
    @DisplayName("ロック中のユーザーは、パスワードが正しくてもログインできず、ロックの案内へ戻る（NF-07）")
    void lockedUserCannotLogin() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString()))
                .willReturn(loginUser(Role.EMPLOYEE, true, OffsetDateTime.now().plusMinutes(10)));
        given(loginAttemptService.recordFailure(anyString(), any(LockedException.class), anyString())).willReturn(true);

        mockMvc.perform(formLogin("/login").userParameter("email").user("employee@example.com").password("password1"))
                .andExpect(redirectedUrl("/login?locked"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("今回の失敗でロックされた（5回目）ときも、ロックの案内へ戻る（NF-07）")
    void fifthFailureShowsLocked() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString())).willReturn(loginUser(Role.EMPLOYEE, true));
        given(loginAttemptService.recordFailure(anyString(), any(BadCredentialsException.class), anyString())).willReturn(true);

        mockMvc.perform(formLogin("/login").userParameter("email").user("employee@example.com").password("wrong-password"))
                .andExpect(redirectedUrl("/login?locked"));
    }

    @Test
    @DisplayName("ログイン画面にロックの案内が表示される（SC-01）")
    void loginPageShowsLockedMessage() throws Exception {
        mockMvc.perform(get("/login").param("locked", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("一時的にロックしています")));
    }

    @Test
    @DisplayName("パスワードが違うとログインできず、エラー表示へ戻る（NF-07）")
    void loginFailsWithWrongPassword() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString())).willReturn(loginUser(Role.EMPLOYEE, true));

        mockMvc.perform(formLogin("/login").userParameter("email").user("employee@example.com").password("wrong-password"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("存在しないメールアドレスでも、パスワード違いと同じエラー表示へ戻る（NF-07）")
    void loginFailsWithUnknownEmail() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString())).willThrow(new UsernameNotFoundException("not found"));

        mockMvc.perform(formLogin("/login").userParameter("email").user("nobody@example.com").password("password1"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("無効のユーザーはログインできない（F-28）")
    void loginFailsWhenDisabled() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString())).willReturn(loginUser(Role.EMPLOYEE, false));

        mockMvc.perform(formLogin("/login").userParameter("email").user("employee@example.com").password("password1"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    // ---- ログイン後の振り分け（D-2） ----

    @Test
    @DisplayName("社員は / から備品一覧へ振り分けられる（D-2）")
    void employeeIsRedirectedToEquipment() throws Exception {
        mockMvc.perform(get("/").with(user(loginUser(Role.EMPLOYEE, true))))
                .andExpect(redirectedUrl("/equipment"));
    }

    @Test
    @DisplayName("管理者は / から貸出状況一覧へ振り分けられる（D-2）")
    void adminIsRedirectedToDashboard() throws Exception {
        mockMvc.perform(get("/").with(user(loginUser(Role.ADMIN, true))))
                .andExpect(redirectedUrl("/admin"));
    }

    // ---- 権限（NF-03） ----

    @Test
    @DisplayName("社員は /admin を表示できない（403）（NF-03）")
    void employeeCannotAccessAdmin() throws Exception {
        mockMvc.perform(get("/admin").with(user(loginUser(Role.EMPLOYEE, true))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("管理者は /admin を表示できる")
    void adminCanAccessAdmin() throws Exception {
        mockMvc.perform(get("/admin").with(user(loginUser(Role.ADMIN, true))))
                .andExpect(status().isOk());
    }

    // ---- ログアウト（F-02、NF-05） ----

    @Test
    @DisplayName("ログアウトすると、ログイン画面へ戻る（F-02）")
    void logout() throws Exception {
        mockMvc.perform(post("/logout").with(user(loginUser(Role.EMPLOYEE, true))).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("CSRF トークンのない POST は拒否される（NF-05）")
    void postWithoutCsrfIsRejected() throws Exception {
        mockMvc.perform(post("/logout").with(user(loginUser(Role.EMPLOYEE, true))))
                .andExpect(status().isForbidden());
    }
}

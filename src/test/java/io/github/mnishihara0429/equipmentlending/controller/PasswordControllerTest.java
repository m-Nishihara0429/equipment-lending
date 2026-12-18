package io.github.mnishihara0429.equipmentlending.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import io.github.mnishihara0429.equipmentlending.service.BusinessRuleException;
import io.github.mnishihara0429.equipmentlending.service.PasswordChangeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * パスワード変更画面と、初回ログイン時の変更強制のテスト（F-03、BR-21）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    PasswordChangeService passwordChangeService;

    @MockitoBean
    UserDetailsService userDetailsService;

    private static LoginUser loginUser(boolean passwordChangeRequired) {
        User user = new User();
        user.setId(5L);
        user.setEmail("employee@example.com");
        user.setName("社員");
        user.setPasswordHash("hash");
        user.setRole(Role.EMPLOYEE);
        user.setEnabled(true);
        user.setPasswordChangeRequired(passwordChangeRequired);
        return new LoginUser(user);
    }

    // ---- 変更の強制（BR-21） ----

    @Test
    @DisplayName("パスワード変更が必要なユーザーは、他の画面に進むとパスワード変更画面へ戻される（BR-21）")
    void forcedUserIsRedirected() throws Exception {
        mockMvc.perform(get("/equipment").with(user(loginUser(true))))
                .andExpect(redirectedUrl("/password"));
    }

    @Test
    @DisplayName("パスワード変更が必要なユーザーにも変更画面は表示でき、案内が出る")
    void forcedUserCanOpenPasswordPage() throws Exception {
        mockMvc.perform(get("/password").with(user(loginUser(true))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("初回ログインのため")));
    }

    @Test
    @DisplayName("パスワード変更が必要なユーザーもログアウトはできる")
    void forcedUserCanLogout() throws Exception {
        mockMvc.perform(post("/logout").with(user(loginUser(true))).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    @DisplayName("パスワード変更が不要なユーザーは、そのまま他の画面を使え、案内も出ない")
    void normalUserIsNotRedirected() throws Exception {
        mockMvc.perform(get("/equipment").with(user(loginUser(false))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/password").with(user(loginUser(false))))
                .andExpect(content().string(not(containsString("初回ログインのため"))));
    }

    // ---- 変更の実行（F-03） ----

    @Test
    @DisplayName("変更に成功すると、/ へリダイレクトし完了メッセージを渡す（U-P2）")
    void changeSuccess() throws Exception {
        given(userDetailsService.loadUserByUsername(anyString())).willReturn(loginUser(false));

        mockMvc.perform(post("/password").with(user(loginUser(true))).with(csrf())
                        .param("currentPassword", "old-pass")
                        .param("newPassword", "new-pass-123")
                        .param("confirmPassword", "new-pass-123"))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("message", "パスワードを変更しました"));

        verify(passwordChangeService).changePassword(5L, "old-pass", "new-pass-123", "new-pass-123");
    }

    @Test
    @DisplayName("未入力の項目があると、同じ画面にエラーを表示し、変更処理は呼ばない（NF-22）")
    void blankInput() throws Exception {
        mockMvc.perform(post("/password").with(user(loginUser(false))).with(csrf())
                        .param("currentPassword", "")
                        .param("newPassword", "new-pass-123")
                        .param("confirmPassword", "new-pass-123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("現在のパスワードを入力してください")));

        verify(passwordChangeService, never()).changePassword(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("業務ルール違反は、該当する項目の下にメッセージを表示する（NF-22）")
    void businessRuleError() throws Exception {
        willThrow(new BusinessRuleException("newPassword", "現在のパスワードと同じものは使えません"))
                .given(passwordChangeService).changePassword(anyLong(), anyString(), anyString(), anyString());

        mockMvc.perform(post("/password").with(user(loginUser(false))).with(csrf())
                        .param("currentPassword", "same-pass")
                        .param("newPassword", "same-pass")
                        .param("confirmPassword", "same-pass"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("現在のパスワードと同じものは使えません")));
    }
}

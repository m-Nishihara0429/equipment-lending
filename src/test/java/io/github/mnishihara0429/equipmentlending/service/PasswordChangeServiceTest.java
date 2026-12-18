package io.github.mnishihara0429.equipmentlending.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.ChangeHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * パスワード変更（PasswordChangeService）の単体テスト。F-03、NF-08、NF-32、BR-18
 */
class PasswordChangeServiceTest {

    private static final long USER_ID = 10L;
    private static final String CURRENT = "current-pass";

    private final UserMapper userMapper = mock(UserMapper.class);
    private final ChangeHistoryMapper changeHistoryMapper = mock(ChangeHistoryMapper.class);
    // BCrypt の強度を最低（4）にしてテストを速くする
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final PasswordChangeService service = new PasswordChangeService(userMapper, changeHistoryMapper, encoder);

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(USER_ID);
        user.setEmail("employee@example.com");
        user.setPasswordHash(encoder.encode(CURRENT));
        user.setRole(Role.EMPLOYEE);
        user.setVersion(3);
        when(userMapper.findById(USER_ID)).thenReturn(user);
        when(userMapper.updatePassword(eq(USER_ID), anyString(), eq(3))).thenReturn(1);
    }

    @Test
    @DisplayName("正しく入力すれば変更でき、変更履歴に値なしで記録される（BR-18）")
    void success() {
        assertThatCode(() -> service.changePassword(USER_ID, CURRENT, "new-pass-123", "new-pass-123"))
                .doesNotThrowAnyException();

        verify(userMapper).updatePassword(eq(USER_ID), anyString(), eq(3));
        verify(changeHistoryMapper).insert(ChangeTargetType.USER, USER_ID, ChangeAction.UPDATE,
                "password", null, null, USER_ID);
    }

    @Test
    @DisplayName("現在のパスワードが違うとエラー")
    void wrongCurrentPassword() {
        assertThatThrownBy(() -> service.changePassword(USER_ID, "wrong", "new-pass-123", "new-pass-123"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("現在のパスワードが違います")
                .extracting("field").isEqualTo("currentPassword");
        verify(userMapper, never()).updatePassword(anyLong(), anyString(), anyInt());
    }

    @Test
    @DisplayName("確認用と一致しないとエラー")
    void confirmMismatch() {
        assertThatThrownBy(() -> service.changePassword(USER_ID, CURRENT, "new-pass-123", "new-pass-999"))
                .hasMessage("確認用のパスワードが一致しません")
                .extracting("field").isEqualTo("confirmPassword");
    }

    @Test
    @DisplayName("7文字だとエラー（NF-08）")
    void tooShort() {
        assertThatThrownBy(() -> service.changePassword(USER_ID, CURRENT, "1234567", "1234567"))
                .hasMessageContaining("8文字以上")
                .extracting("field").isEqualTo("newPassword");
    }

    @Test
    @DisplayName("メールアドレスと同じだとエラー（NF-08）")
    void sameAsEmail() {
        assertThatThrownBy(() -> service.changePassword(USER_ID, CURRENT, "employee@example.com", "employee@example.com"))
                .hasMessageContaining("メールアドレスと同じ");
    }

    @Test
    @DisplayName("現在と同じパスワードだとエラー（NF-08）")
    void sameAsCurrent() {
        assertThatThrownBy(() -> service.changePassword(USER_ID, CURRENT, CURRENT, CURRENT))
                .hasMessage("現在のパスワードと同じものは使えません");
        verify(userMapper, never()).updatePassword(anyLong(), anyString(), anyInt());
    }

    @Test
    @DisplayName("他の操作が先に更新していたらエラーになり、履歴も記録しない（楽観ロック、NF-32）")
    void optimisticLockFailure() {
        when(userMapper.updatePassword(eq(USER_ID), anyString(), eq(3))).thenReturn(0);

        assertThatThrownBy(() -> service.changePassword(USER_ID, CURRENT, "new-pass-123", "new-pass-123"))
                .hasMessageContaining("他の操作")
                .extracting("field").isNull();
        verify(changeHistoryMapper, never()).insert(
                org.mockito.ArgumentMatchers.any(), anyLong(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }
}

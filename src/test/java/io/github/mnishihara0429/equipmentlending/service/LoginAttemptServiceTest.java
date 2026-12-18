package io.github.mnishihara0429.equipmentlending.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.mnishihara0429.equipmentlending.domain.LoginResult;
import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.LoginHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;

/**
 * ログインの後処理（LoginAttemptService）の単体テスト。NF-07、NF-63
 */
class LoginAttemptServiceTest {

    private static final String IP = "127.0.0.1";

    private final UserMapper userMapper = mock(UserMapper.class);
    private final LoginHistoryMapper loginHistoryMapper = mock(LoginHistoryMapper.class);
    private final LoginAttemptService service = new LoginAttemptService(userMapper, loginHistoryMapper);

    private static User user(OffsetDateTime lockedUntil) {
        User user = new User();
        user.setId(7L);
        user.setEmail("employee@example.com");
        user.setRole(Role.EMPLOYEE);
        user.setLockedUntil(lockedUntil);
        return user;
    }

    @Test
    @DisplayName("成功：失敗回数をリセットし、SUCCESS を記録する")
    void success() {
        service.recordSuccess(7L, "employee@example.com", IP);

        verify(userMapper).resetLoginFailures(7L);
        verify(loginHistoryMapper).insert("employee@example.com", 7L, LoginResult.SUCCESS, IP);
    }

    @Test
    @DisplayName("パスワード違い：失敗回数を数え、FAILURE を記録する。ロック前なら false")
    void badCredentialsBeforeLock() {
        when(userMapper.findByEmail("employee@example.com")).thenReturn(user(null));
        when(userMapper.findById(7L)).thenReturn(user(null));

        boolean locked = service.recordFailure(" Employee@Example.com ", new BadCredentialsException("x"), IP);

        assertThat(locked).isFalse();
        verify(userMapper).recordLoginFailure(7L, LoginAttemptService.MAX_FAILURES, LoginAttemptService.LOCK_MINUTES);
        verify(loginHistoryMapper).insert("employee@example.com", 7L, LoginResult.FAILURE, IP);
    }

    @Test
    @DisplayName("パスワード違いでロックされた（5回目）：true を返す")
    void badCredentialsCausesLock() {
        when(userMapper.findByEmail("employee@example.com")).thenReturn(user(null));
        when(userMapper.findById(7L)).thenReturn(user(OffsetDateTime.now().plusMinutes(15)));

        boolean locked = service.recordFailure("employee@example.com", new BadCredentialsException("x"), IP);

        assertThat(locked).isTrue();
        verify(loginHistoryMapper).insert("employee@example.com", 7L, LoginResult.FAILURE, IP);
    }

    @Test
    @DisplayName("ロック中：失敗回数は数えず、LOCKED を記録して true を返す")
    void locked() {
        when(userMapper.findByEmail("employee@example.com")).thenReturn(user(OffsetDateTime.now().plusMinutes(10)));

        boolean locked = service.recordFailure("employee@example.com", new LockedException("x"), IP);

        assertThat(locked).isTrue();
        verify(userMapper, never()).recordLoginFailure(anyLong(), anyInt(), anyInt());
        verify(loginHistoryMapper).insert("employee@example.com", 7L, LoginResult.LOCKED, IP);
    }

    @Test
    @DisplayName("存在しないメールアドレス：数えずに、ユーザーなし（null）で FAILURE を記録する")
    void unknownEmail() {
        boolean locked = service.recordFailure("nobody@example.com", new BadCredentialsException("x"), IP);

        assertThat(locked).isFalse();
        verify(userMapper, never()).recordLoginFailure(anyLong(), anyInt(), anyInt());
        verify(loginHistoryMapper).insert("nobody@example.com", null, LoginResult.FAILURE, IP);
    }

    @Test
    @DisplayName("無効のユーザー：数えずに FAILURE を記録する")
    void disabledUser() {
        when(userMapper.findByEmail("employee@example.com")).thenReturn(user(null));

        boolean locked = service.recordFailure("employee@example.com", new DisabledException("x"), IP);

        assertThat(locked).isFalse();
        verify(userMapper, never()).recordLoginFailure(anyLong(), anyInt(), anyInt());
        verify(loginHistoryMapper).insert("employee@example.com", 7L, LoginResult.FAILURE, IP);
    }

    @Test
    @DisplayName("長すぎるメールアドレスは255文字に切り詰めて記録する")
    void longEmailIsTruncated() {
        String longEmail = "a".repeat(300) + "@example.com";

        service.recordFailure(longEmail, new BadCredentialsException("x"), IP);

        verify(loginHistoryMapper).insert("a".repeat(255), null, LoginResult.FAILURE, IP);
    }
}

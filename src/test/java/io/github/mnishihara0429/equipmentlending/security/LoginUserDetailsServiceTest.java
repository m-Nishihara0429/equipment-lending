package io.github.mnishihara0429.equipmentlending.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * ログイン時のユーザー検索（LoginUserDetailsService）と LoginUser の単体テスト。
 */
class LoginUserDetailsServiceTest {

    private final UserMapper userMapper = mock(UserMapper.class);
    private final LoginUserDetailsService service = new LoginUserDetailsService(userMapper);

    private static User user(String email) {
        User user = new User();
        user.setId(1L);
        user.setEmail(email);
        user.setName("社員");
        user.setPasswordHash("hash");
        user.setRole(Role.EMPLOYEE);
        user.setEnabled(true);
        return user;
    }

    @Test
    @DisplayName("大文字・前後の空白を含むメールアドレスでも、小文字にそろえて検索する")
    void normalizesEmail() {
        when(userMapper.findByEmail("employee@example.com")).thenReturn(user("employee@example.com"));

        UserDetails result = service.loadUserByUsername("  Employee@Example.COM ");

        assertThat(result.getUsername()).isEqualTo("employee@example.com");
        assertThat(result.getAuthorities()).extracting("authority").containsExactly("ROLE_EMPLOYEE");
    }

    @Test
    @DisplayName("見つからなければ UsernameNotFoundException")
    void notFound() {
        assertThatThrownBy(() -> service.loadUserByUsername("nobody@example.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    @DisplayName("ロック期限が未来ならロック中、過去なら解除済み（NF-07）")
    void lockedUntil() {
        User locked = user("a@example.com");
        locked.setLockedUntil(OffsetDateTime.now().plusMinutes(10));
        assertThat(new LoginUser(locked).isAccountNonLocked()).isFalse();

        User unlocked = user("b@example.com");
        unlocked.setLockedUntil(OffsetDateTime.now().minusMinutes(1));
        assertThat(new LoginUser(unlocked).isAccountNonLocked()).isTrue();
    }
}

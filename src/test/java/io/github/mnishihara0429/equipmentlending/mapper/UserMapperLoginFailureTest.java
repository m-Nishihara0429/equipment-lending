package io.github.mnishihara0429.equipmentlending.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.mnishihara0429.equipmentlending.domain.LoginResult;
import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * ログイン失敗回数・ロックの SQL を、実際の PostgreSQL で確かめるテスト（NF-07）。
 * テストに @Transactional を付けると、テストが終わるたびに自動で ROLLBACK され、データは残らない。
 */
@SpringBootTest
@Transactional
class UserMapperLoginFailureTest {

    @Autowired
    UserMapper userMapper;

    @Autowired
    LoginHistoryMapper loginHistoryMapper;

    private long userId;

    @BeforeEach
    void insertUser() {
        User user = new User();
        user.setEmail("lock-test@example.com");
        user.setName("ロック確認用");
        user.setPasswordHash("hash");
        user.setRole(Role.EMPLOYEE);
        user.setEnabled(true);
        user.setPasswordChangeRequired(false);
        userMapper.insert(user);
        userId = user.getId();
    }

    @Test
    @DisplayName("4回目まではロックされず、5回目でロック（15分）され、回数は 0 に戻る")
    void lockAfterFiveFailures() {
        for (int i = 1; i <= 4; i++) {
            userMapper.recordLoginFailure(userId, 5, 15);
        }
        User afterFour = userMapper.findById(userId);
        assertThat(afterFour.getFailedLoginCount()).isEqualTo(4);
        assertThat(afterFour.getLockedUntil()).isNull();

        userMapper.recordLoginFailure(userId, 5, 15);
        User afterFive = userMapper.findById(userId);
        assertThat(afterFive.getFailedLoginCount()).isZero();
        assertThat(afterFive.getLockedUntil())
                .isCloseTo(OffsetDateTime.now().plusMinutes(15), within(1, ChronoUnit.MINUTES));
    }

    @Test
    @DisplayName("成功時のリセットで、失敗回数とロックが解除される")
    void resetClearsFailuresAndLock() {
        for (int i = 1; i <= 5; i++) {
            userMapper.recordLoginFailure(userId, 5, 15);
        }
        userMapper.recordLoginFailure(userId, 5, 15); // ロック中にさらに1回

        userMapper.resetLoginFailures(userId);

        User user = userMapper.findById(userId);
        assertThat(user.getFailedLoginCount()).isZero();
        assertThat(user.getLockedUntil()).isNull();
    }

    @Test
    @DisplayName("ログイン履歴は、ユーザーなし（null）でも記録できる")
    void insertLoginHistory() {
        loginHistoryMapper.insert("nobody@example.com", null, LoginResult.FAILURE, "127.0.0.1");
        loginHistoryMapper.insert("lock-test@example.com", userId, LoginResult.SUCCESS, "0:0:0:0:0:0:0:1");
    }
}

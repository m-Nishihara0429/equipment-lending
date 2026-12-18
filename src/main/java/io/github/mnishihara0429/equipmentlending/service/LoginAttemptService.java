package io.github.mnishihara0429.equipmentlending.service;

import io.github.mnishihara0429.equipmentlending.domain.LoginResult;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.LoginHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ログインの成功・失敗の後処理：失敗回数によるロック（NF-07）と、ログイン履歴の記録（NF-63）。
 */
@Service
public class LoginAttemptService {

    /** この回数続けて失敗したらロックする（NF-07） */
    public static final int MAX_FAILURES = 5;
    /** ロックする時間（分）（NF-07） */
    public static final int LOCK_MINUTES = 15;

    /** login_histories.email の最大文字数 */
    private static final int EMAIL_MAX_LENGTH = 255;

    private final UserMapper userMapper;
    private final LoginHistoryMapper loginHistoryMapper;

    public LoginAttemptService(UserMapper userMapper, LoginHistoryMapper loginHistoryMapper) {
        this.userMapper = userMapper;
        this.loginHistoryMapper = loginHistoryMapper;
    }

    /** ログイン成功：失敗回数とロックを解除し、履歴に記録する */
    @Transactional
    public void recordSuccess(long userId, String email, String ipAddress) {
        userMapper.resetLoginFailures(userId);
        loginHistoryMapper.insert(email, userId, LoginResult.SUCCESS, ipAddress);
    }

    /**
     * ログイン失敗：パスワード違いなら失敗回数を数え、履歴に記録する。
     *
     * @param inputEmail ログイン画面で入力されたメールアドレス（存在しないものも含む）
     * @param exception  Spring Security が知らせてきた失敗の理由
     * @return ロック中（今回の失敗でロックされた場合を含む）なら true。画面にロックを知らせるために使う
     */
    @Transactional
    public boolean recordFailure(String inputEmail, AuthenticationException exception, String ipAddress) {
        String email = normalize(inputEmail);
        User user = email.isEmpty() ? null : userMapper.findByEmail(email);
        Long userId = user == null ? null : user.getId();

        // ロック中のため拒否された（パスワードが正しくても拒否される）
        if (exception instanceof LockedException) {
            loginHistoryMapper.insert(truncate(email), userId, LoginResult.LOCKED, ipAddress);
            return true;
        }

        // 存在するユーザーのパスワード違いだけを数える。
        // 存在しないメールアドレスは数える対象がなく、無効のユーザーは DisabledException になるので数えない
        boolean lockedNow = false;
        if (user != null && exception instanceof BadCredentialsException) {
            userMapper.recordLoginFailure(user.getId(), MAX_FAILURES, LOCK_MINUTES);
            User updated = userMapper.findById(user.getId());
            lockedNow = updated.getLockedUntil() != null && updated.getLockedUntil().isAfter(OffsetDateTime.now());
        }
        loginHistoryMapper.insert(truncate(email), userId, LoginResult.FAILURE, ipAddress);
        return lockedNow;
    }

    private static String normalize(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    /** 入力が長すぎても履歴の記録で失敗しないように切り詰める */
    private static String truncate(String email) {
        return email.length() <= EMAIL_MAX_LENGTH ? email : email.substring(0, EMAIL_MAX_LENGTH);
    }
}

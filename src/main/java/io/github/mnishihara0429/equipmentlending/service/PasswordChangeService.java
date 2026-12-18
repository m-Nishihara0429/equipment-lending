package io.github.mnishihara0429.equipmentlending.service;

import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.PasswordPolicy;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.ChangeHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 本人によるパスワード変更（F-03）。
 */
@Service
public class PasswordChangeService {

    private final UserMapper userMapper;
    private final ChangeHistoryMapper changeHistoryMapper;
    private final PasswordEncoder passwordEncoder;

    public PasswordChangeService(UserMapper userMapper,
                                 ChangeHistoryMapper changeHistoryMapper,
                                 PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.changeHistoryMapper = changeHistoryMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * パスワードを変更する。ルールに合わなければ BusinessRuleException を投げる。
     *
     * @param userId          ログイン中のユーザーの id（本人のパスワードだけを変更できる）
     * @param currentPassword 現在のパスワード
     * @param newPassword     新しいパスワード
     * @param confirmPassword 新しいパスワード（確認用）
     */
    @Transactional
    public void changePassword(long userId, String currentPassword, String newPassword, String confirmPassword) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new IllegalStateException("ユーザーが見つかりません: id=" + userId);
        }

        // 本人確認：現在のパスワードが正しいこと
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("currentPassword", "現在のパスワードが違います");
        }
        // 入力ミスの防止：確認用と一致すること
        if (!newPassword.equals(confirmPassword)) {
            throw new BusinessRuleException("confirmPassword", "確認用のパスワードが一致しません");
        }
        // NF-08：8文字以上、メールアドレスと同じは不可
        List<String> violations = PasswordPolicy.violations(newPassword, user.getEmail());
        if (!violations.isEmpty()) {
            throw new BusinessRuleException("newPassword", violations.get(0));
        }
        // NF-08：現在と同じパスワードは不可（初回変更の強制 BR-21 を意味のあるものにするため）
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("newPassword", "現在のパスワードと同じものは使えません");
        }

        int updated = userMapper.updatePassword(userId, passwordEncoder.encode(newPassword), user.getVersion());
        if (updated == 0) {
            // 楽観ロック：読み込んだ後に、他の処理（管理者による初期化など）が先に更新していた（NF-32）
            throw new BusinessRuleException(null,
                    "他の操作でユーザー情報が更新されたため、変更できませんでした。もう一度やり直してください");
        }

        // BR-18：変更したことだけを記録し、パスワードの値は記録しない
        changeHistoryMapper.insert(ChangeTargetType.USER, userId, ChangeAction.UPDATE,
                "password", null, null, userId);
    }
}

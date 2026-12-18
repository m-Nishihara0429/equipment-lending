package io.github.mnishihara0429.equipmentlending.service;

import io.github.mnishihara0429.equipmentlending.config.InitialAdminProperties;
import io.github.mnishihara0429.equipmentlending.config.InitialAdminProperties.Admin;
import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.ChangeHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理者が1人もいないときに、最初の管理者2名を作る（BR-17）。
 * 作った管理者は、初回ログイン時にパスワード変更を強制される（BR-21）。
 */
@Service
public class InitialAdminService {

    private static final Logger log = LoggerFactory.getLogger(InitialAdminService.class);

    /** パスワードの最小文字数（NF-08） */
    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserMapper userMapper;
    private final ChangeHistoryMapper changeHistoryMapper;
    private final PasswordEncoder passwordEncoder;
    private final InitialAdminProperties properties;

    // コンストラクタインジェクション：必要な部品を Spring が渡してくれる（DI）
    public InitialAdminService(UserMapper userMapper,
                               ChangeHistoryMapper changeHistoryMapper,
                               PasswordEncoder passwordEncoder,
                               InitialAdminProperties properties) {
        this.userMapper = userMapper;
        this.changeHistoryMapper = changeHistoryMapper;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    /**
     * 管理者が1人もいなければ、設定の値で管理者2名を作る。
     * 2名の登録と変更履歴の記録は1つのトランザクションで行い、途中で失敗したら全部取り消す。
     */
    @Transactional
    public void createIfNoAdmin() {
        if (userMapper.countByRole(Role.ADMIN) > 0) {
            log.info("管理者が登録済みのため、最初の管理者の作成は行いません");
            return;
        }

        List<Admin> admins = List.of(
                normalize(properties.admin1()),
                normalize(properties.admin2()));
        validate(admins);

        for (Admin admin : admins) {
            User user = new User();
            user.setEmail(admin.email());
            user.setName(admin.name());
            user.setPasswordHash(passwordEncoder.encode(admin.password()));
            user.setRole(Role.ADMIN);
            user.setEnabled(true);
            user.setPasswordChangeRequired(true); // BR-21
            userMapper.insert(user);

            // BR-18：登録を変更履歴に残す。操作者はシステム（null）
            changeHistoryMapper.insert(ChangeTargetType.USER, user.getId(), ChangeAction.CREATE,
                    null, null, null, null);
            log.info("最初の管理者を作成しました: {}", admin.email());
        }
    }

    /** 前後の空白を除き、メールアドレスを小文字にそろえる */
    private static Admin normalize(Admin admin) {
        if (admin == null) {
            return new Admin(null, null, null);
        }
        return new Admin(
                admin.email() == null ? null : admin.email().strip().toLowerCase(Locale.ROOT),
                admin.name() == null ? null : admin.name().strip(),
                admin.password());
    }

    /** 設定値をチェックし、問題があれば起動を止める（どこを直せばよいかをメッセージに出す） */
    static void validate(List<Admin> admins) {
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < admins.size(); i++) {
            Admin admin = admins.get(i);
            String prefix = "EQL_INITIAL_ADMIN" + (i + 1) + "_";
            if (isBlank(admin.email())) {
                errors.add(prefix + "EMAIL が設定されていません");
            }
            if (isBlank(admin.name())) {
                errors.add(prefix + "NAME が設定されていません");
            }
            if (isBlank(admin.password())) {
                errors.add(prefix + "PASSWORD が設定されていません");
            } else {
                if (admin.password().length() < MIN_PASSWORD_LENGTH) {
                    errors.add(prefix + "PASSWORD は" + MIN_PASSWORD_LENGTH + "文字以上にしてください（NF-08）");
                }
                if (admin.password().equalsIgnoreCase(admin.email())) {
                    errors.add(prefix + "PASSWORD にメールアドレスと同じ値は使えません（NF-08）");
                }
            }
        }
        if (errors.isEmpty() && admins.get(0).email().equals(admins.get(1).email())) {
            errors.add("EQL_INITIAL_ADMIN1_EMAIL と EQL_INITIAL_ADMIN2_EMAIL は別のメールアドレスにしてください（BR-17：管理者は2名以上）");
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException(
                    "管理者が1人も登録されていないため、最初の管理者2名を作成しようとしましたが、設定に問題があります。"
                    + "環境変数を設定してから起動し直してください。\n- " + String.join("\n- ", errors));
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

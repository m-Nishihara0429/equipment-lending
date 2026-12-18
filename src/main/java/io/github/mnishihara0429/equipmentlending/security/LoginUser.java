package io.github.mnishihara0429.equipmentlending.security;

import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * ログイン中のユーザー。Spring Security はこのオブジェクトでユーザーを扱う。
 * 画面やサーバーの処理では、ここから「誰が操作しているか」（id・権限）を取り出す。
 */
public class LoginUser implements UserDetails {

    private final long id;
    private final String email;
    private final String name;
    private final String passwordHash;
    private final Role role;
    private final boolean enabled;
    private final boolean passwordChangeRequired;
    private final OffsetDateTime lockedUntil;

    public LoginUser(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.name = user.getName();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        this.enabled = user.isEnabled();
        this.passwordChangeRequired = user.isPasswordChangeRequired();
        this.lockedUntil = user.getLockedUntil();
    }

    public long getId() { return id; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public Role getRole() { return role; }
    public boolean isAdmin() { return role == Role.ADMIN; }
    public boolean isPasswordChangeRequired() { return passwordChangeRequired; }

    /** 権限。Spring Security では "ROLE_" を付けた名前で扱う（例：ROLE_ADMIN） */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /** ログインIDとして使う値（メールアドレス） */
    @Override
    public String getUsername() { return email; }

    @Override
    public String getPassword() { return passwordHash; }

    /** 無効のユーザーはログインできない（F-28、BR-19） */
    @Override
    public boolean isEnabled() { return enabled; }

    /** ロック期限が未来ならロック中（NF-07） */
    @Override
    public boolean isAccountNonLocked() {
        return lockedUntil == null || lockedUntil.isBefore(OffsetDateTime.now());
    }
}

package io.github.mnishihara0429.equipmentlending.security;

import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.mapper.UserMapper;
import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * ログイン時に、入力されたメールアドレスのユーザーをデータベースから探す（F-01）。
 * パスワードの照合は Spring Security が行う（BCrypt のハッシュ値と比べる）。
 */
@Service
public class LoginUserDetailsService implements UserDetailsService {

    private final UserMapper userMapper;

    public LoginUserDetailsService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        // メールアドレスは小文字で保存しているので、入力も小文字にそろえて探す
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        User user = userMapper.findByEmail(normalized);
        if (user == null) {
            // 画面には「メールアドレスまたはパスワードが違います」とだけ出す（NF-07）
            throw new UsernameNotFoundException("user not found");
        }
        return new LoginUser(user);
    }
}

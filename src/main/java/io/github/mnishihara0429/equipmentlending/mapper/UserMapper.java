package io.github.mnishihara0429.equipmentlending.mapper;

import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * users テーブルへのアクセス。SQL は resources/mapper/UserMapper.xml に書く。
 */
@Mapper
public interface UserMapper {

    /** メールアドレス（小文字）でユーザーを探す。見つからなければ null */
    User findByEmail(@Param("email") String email);

    /** 指定した権限のユーザー数（無効のユーザーも含む） */
    long countByRole(@Param("role") Role role);

    /** ユーザーを登録する。採番された id は user.id に設定される */
    void insert(User user);
}

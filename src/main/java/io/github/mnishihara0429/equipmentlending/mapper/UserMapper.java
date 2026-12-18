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

    /** id でユーザーを探す。見つからなければ null */
    User findById(@Param("id") long id);

    /**
     * パスワードを変更し、「パスワード変更が必要」を解除する（F-03、BR-21）。
     * version が読み込んだ時と同じときだけ更新する（楽観ロック。NF-32）。
     *
     * @return 更新した行数。0 なら他の処理が先に更新していた
     */
    int updatePassword(@Param("id") long id,
                       @Param("passwordHash") String passwordHash,
                       @Param("version") int version);

    /**
     * ログイン失敗を1回数える。失敗回数が maxFailures に達したら、lockMinutes 分ロックして回数を 0 に戻す（NF-07）。
     * 同時に何回失敗しても数え漏れが起きないよう、読み込まずに SQL の中で数える。
     * ※ ユーザー情報の変更ではないため version（楽観ロック）は変えない
     */
    void recordLoginFailure(@Param("id") long id,
                            @Param("maxFailures") int maxFailures,
                            @Param("lockMinutes") int lockMinutes);

    /** ログイン成功時に、失敗回数とロックを解除する（NF-07） */
    void resetLoginFailures(@Param("id") long id);

    /** 指定した権限のユーザー数（無効のユーザーも含む） */
    long countByRole(@Param("role") Role role);

    /** ユーザーを登録する。採番された id は user.id に設定される */
    void insert(User user);
}

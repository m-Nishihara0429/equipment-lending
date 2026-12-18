package io.github.mnishihara0429.equipmentlending.mapper;

import io.github.mnishihara0429.equipmentlending.domain.LoginResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * login_histories テーブル（ログイン履歴。NF-63）へのアクセス。
 * 追加のみ。更新・削除のメソッドは作らない（P-7）。
 */
@Mapper
public interface LoginHistoryMapper {

    /**
     * ログイン履歴を1行追加する。
     *
     * @param email     ログイン画面で入力されたメールアドレス
     * @param userId    該当するユーザーの id。存在しないメールアドレスなら null
     * @param ipAddress 接続元の IP アドレス
     */
    void insert(@Param("email") String email,
                @Param("userId") Long userId,
                @Param("result") LoginResult result,
                @Param("ipAddress") String ipAddress);
}

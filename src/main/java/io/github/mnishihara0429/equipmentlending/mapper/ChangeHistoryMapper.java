package io.github.mnishihara0429.equipmentlending.mapper;

import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * change_histories テーブル（変更履歴。BR-18）へのアクセス。
 * 追加のみ。更新・削除のメソッドは作らない（P-7）。
 */
@Mapper
public interface ChangeHistoryMapper {

    /**
     * 変更履歴を1行追加する。
     *
     * @param operatorId 操作したユーザーの id。システムによる操作は null（DB-2）
     */
    void insert(@Param("targetType") ChangeTargetType targetType,
                @Param("targetId") long targetId,
                @Param("action") ChangeAction action,
                @Param("fieldName") String fieldName,
                @Param("oldValue") String oldValue,
                @Param("newValue") String newValue,
                @Param("operatorId") Long operatorId);
}

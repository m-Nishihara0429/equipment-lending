package io.github.mnishihara0429.equipmentlending.mapper;

import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * equipment テーブルへのアクセス。
 */
@Mapper
public interface EquipmentMapper {

    /**
     * 備品を検索する（管理者用。修理中・廃棄も含む）。条件が null のものは絞り込まない。
     *
     * @param keywordPattern 資産番号・名称の部分一致に使う LIKE のパターン（例：%PC%）。null なら絞り込まない
     */
    List<Equipment> search(@Param("keywordPattern") String keywordPattern,
                           @Param("categoryId") Long categoryId,
                           @Param("status") EquipmentStatus status);

    /** 資産番号で備品を探す。見つからなければ null */
    Equipment findByAssetNumber(@Param("assetNumber") String assetNumber);

    /** 備品を登録する。採番された id は equipment.id に設定される */
    void insert(Equipment equipment);

    /** id で備品を探す。見つからなければ null */
    Equipment findById(@Param("id") long id);

    /**
     * id で備品を探し、その行をロックする（SELECT ... FOR UPDATE）。
     * トランザクションが終わるまで、他の処理は同じ備品の行を変更・ロックできず待たされる。
     */
    Equipment findByIdForUpdate(@Param("id") long id);

    /**
     * 備品を更新する（楽観ロック。NF-32）。version が一致したときだけ更新し、version を1増やす。
     *
     * @return 更新した行数。0 なら他の人が先に更新していた
     */
    int update(Equipment equipment);
}

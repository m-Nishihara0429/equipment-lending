package io.github.mnishihara0429.equipmentlending.mapper;

import io.github.mnishihara0429.equipmentlending.domain.LoanRequestStatus;
import java.util.Collection;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * loan_requests テーブル（申請）へのアクセス。申請機能（F-13〜）の実装時にメソッドを追加していく。
 */
@Mapper
public interface LoanRequestMapper {

    /** 指定した備品の、指定したステータスの申請の件数 */
    int countByEquipmentIdAndStatuses(@Param("equipmentId") long equipmentId,
                                      @Param("statuses") Collection<LoanRequestStatus> statuses);
}

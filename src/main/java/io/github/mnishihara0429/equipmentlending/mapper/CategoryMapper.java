package io.github.mnishihara0429.equipmentlending.mapper;

import io.github.mnishihara0429.equipmentlending.domain.Category;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * categories テーブルへのアクセス。
 */
@Mapper
public interface CategoryMapper {

    /** すべてのカテゴリ（id 順） */
    List<Category> findAll();

    /** id でカテゴリを探す。見つからなければ null */
    Category findById(@Param("id") long id);
}

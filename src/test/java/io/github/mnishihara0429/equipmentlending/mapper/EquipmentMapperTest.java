package io.github.mnishihara0429.equipmentlending.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mnishihara0429.equipmentlending.domain.Category;
import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

/**
 * 備品の検索・登録の SQL を、実際の PostgreSQL で確かめるテスト。終わると ROLLBACK される。
 * 既存データと混ざらないよう、資産番号は「ZZTEST-」で始まるものを使い、キーワードで絞って確かめる。
 */
@SpringBootTest
@Transactional
class EquipmentMapperTest {

    @Autowired
    EquipmentMapper equipmentMapper;

    @Autowired
    CategoryMapper categoryMapper;

    private Category pc;
    private Category projector;

    @BeforeEach
    void insertEquipment() {
        List<Category> categories = categoryMapper.findAll();
        pc = categories.get(0);
        projector = categories.get(1);
        insert("ZZTEST-0002", "テスト用PC 50%_off", pc, EquipmentStatus.AVAILABLE);
        insert("ZZTEST-0001", "テスト用PC", pc, EquipmentStatus.IN_REPAIR);
        insert("ZZTEST-0003", "テスト用プロジェクター", projector, EquipmentStatus.DISPOSED);
    }

    private void insert(String assetNumber, String name, Category category, EquipmentStatus status) {
        Equipment e = new Equipment();
        e.setAssetNumber(assetNumber);
        e.setName(name);
        e.setCategoryId(category.getId());
        e.setStatus(status);
        equipmentMapper.insert(e);
        assertThat(e.getId()).isNotNull();
    }

    private static List<String> assetNumbers(List<Equipment> list) {
        return list.stream().map(Equipment::getAssetNumber).toList();
    }

    @Test
    @DisplayName("キーワードは資産番号・名称の部分一致（大文字小文字を区別しない）で、資産番号順に並ぶ。修理中・廃棄も含む")
    void searchByKeyword() {
        List<Equipment> result = equipmentMapper.search("%zztest%", null, null);

        assertThat(assetNumbers(result)).containsExactly("ZZTEST-0001", "ZZTEST-0002", "ZZTEST-0003");
        assertThat(result.get(0).getCategoryName()).isEqualTo(pc.getName());
        assertThat(result.get(0).getStatus()).isEqualTo(EquipmentStatus.IN_REPAIR);
    }

    @Test
    @DisplayName("カテゴリと状態で絞り込める")
    void searchByCategoryAndStatus() {
        assertThat(assetNumbers(equipmentMapper.search("%ZZTEST%", projector.getId(), null)))
                .containsExactly("ZZTEST-0003");
        assertThat(assetNumbers(equipmentMapper.search("%ZZTEST%", pc.getId(), EquipmentStatus.AVAILABLE)))
                .containsExactly("ZZTEST-0002");
    }

    @Test
    @DisplayName("エスケープした % _ は文字そのものとして一致する")
    void searchEscapedWildcard() {
        assertThat(assetNumbers(equipmentMapper.search("%50\\%\\_off%", null, null)))
                .containsExactly("ZZTEST-0002");
        assertThat(equipmentMapper.search("%テスト\\_PC%", null, null)).isEmpty();
    }

    @Test
    @DisplayName("資産番号で1件探せる。重複した資産番号は一意制約で登録できない（BR-23）")
    void findByAssetNumberAndUnique() {
        assertThat(equipmentMapper.findByAssetNumber("ZZTEST-0001").getName()).isEqualTo("テスト用PC");
        assertThat(equipmentMapper.findByAssetNumber("ZZTEST-9999")).isNull();

        assertThatThrownBy(() -> insert("ZZTEST-0001", "重複", pc, EquipmentStatus.AVAILABLE))
                .isInstanceOf(DuplicateKeyException.class);
    }
}

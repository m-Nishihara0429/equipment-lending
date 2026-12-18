package io.github.mnishihara0429.equipmentlending.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.mnishihara0429.equipmentlending.domain.Category;
import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.mapper.CategoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.ChangeHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.EquipmentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

/**
 * 備品管理（EquipmentService）の単体テスト。F-26、BR-18、BR-23
 */
class EquipmentServiceTest {

    private static final long CATEGORY_ID = 1L;
    private static final long ADMIN_ID = 2L;

    private final EquipmentMapper equipmentMapper = mock(EquipmentMapper.class);
    private final CategoryMapper categoryMapper = mock(CategoryMapper.class);
    private final ChangeHistoryMapper changeHistoryMapper = mock(ChangeHistoryMapper.class);
    private final EquipmentService service = new EquipmentService(equipmentMapper, categoryMapper, changeHistoryMapper);

    @BeforeEach
    void setUp() {
        Category category = new Category();
        category.setId(CATEGORY_ID);
        when(categoryMapper.findById(CATEGORY_ID)).thenReturn(category);
        // insert されたら、DB が採番したかのように id=100 を入れる
        doAnswer(invocation -> {
            invocation.<Equipment>getArgument(0).setId(100L);
            return null;
        }).when(equipmentMapper).insert(any());
    }

    @Test
    @DisplayName("資産番号は前後の空白を除いて大文字で保存し、備考の空欄は null にする（BR-23）")
    void registerNormalizes() {
        long id = service.register("  pc-0001 ", " ThinkPad ", CATEGORY_ID, EquipmentStatus.AVAILABLE, "  ", ADMIN_ID);

        ArgumentCaptor<Equipment> captor = ArgumentCaptor.forClass(Equipment.class);
        verify(equipmentMapper).insert(captor.capture());
        Equipment saved = captor.getValue();
        assertThat(id).isEqualTo(100L);
        assertThat(saved.getAssetNumber()).isEqualTo("PC-0001");
        assertThat(saved.getName()).isEqualTo("ThinkPad");
        assertThat(saved.getNote()).isNull();
    }

    @Test
    @DisplayName("登録すると、操作した管理者で変更履歴（CREATE）に記録される（BR-18）")
    void registerRecordsHistory() {
        service.register("PC-0001", "ThinkPad", CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID);

        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, 100L, ChangeAction.CREATE,
                null, null, null, ADMIN_ID);
    }

    @Test
    @DisplayName("資産番号が登録済みなら、大文字・小文字の違いがあってもエラーにする（BR-23）")
    void duplicateAssetNumber() {
        when(equipmentMapper.findByAssetNumber("PC-0001")).thenReturn(new Equipment());

        assertThatThrownBy(() -> service.register("pc-0001", "ThinkPad", CATEGORY_ID,
                EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("この資産番号はすでに登録されています");
        verify(equipmentMapper, never()).insert(any());
    }

    @Test
    @DisplayName("同時登録で一意制約に違反した場合も、同じエラーメッセージにする（P-9）")
    void duplicateKeyOnInsert() {
        doThrow(new DuplicateKeyException("dup")).when(equipmentMapper).insert(any());

        assertThatThrownBy(() -> service.register("PC-0001", "ThinkPad", CATEGORY_ID,
                EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("この資産番号はすでに登録されています");
        verify(changeHistoryMapper, never()).insert(any(), anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("状態「廃棄」では登録できない（BR-24）。「修理中」は登録できる")
    void disposedNotRegistrable() {
        assertThatThrownBy(() -> service.register("PC-0001", "ThinkPad", CATEGORY_ID,
                EquipmentStatus.DISPOSED, null, ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("登録時の状態は「利用可能」か「修理中」を選んでください");
        verify(equipmentMapper, never()).insert(any());

        assertThat(service.register("PC-0002", "ThinkPad", CATEGORY_ID,
                EquipmentStatus.IN_REPAIR, null, ADMIN_ID)).isEqualTo(100L);
    }

    @Test
    @DisplayName("存在しないカテゴリを指定するとエラーにする")
    void unknownCategory() {
        assertThatThrownBy(() -> service.register("PC-0001", "ThinkPad", 999L,
                EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("カテゴリを選択してください");
    }

    @Test
    @DisplayName("検索キーワードの % _ \\ は文字そのものとして扱う（空欄なら絞り込まない）")
    void likePattern() {
        assertThat(EquipmentService.toLikePattern(null)).isNull();
        assertThat(EquipmentService.toLikePattern("  ")).isNull();
        assertThat(EquipmentService.toLikePattern(" PC ")).isEqualTo("%PC%");
        assertThat(EquipmentService.toLikePattern("50%_a\\b")).isEqualTo("%50\\%\\_a\\\\b%");
    }
}

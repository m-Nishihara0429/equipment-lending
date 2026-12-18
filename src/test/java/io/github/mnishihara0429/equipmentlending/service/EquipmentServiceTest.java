package io.github.mnishihara0429.equipmentlending.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
import io.github.mnishihara0429.equipmentlending.mapper.LoanRequestMapper;
import io.github.mnishihara0429.equipmentlending.domain.ChangeHistory;
import io.github.mnishihara0429.equipmentlending.domain.LoanRequestStatus;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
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
    private static final long OTHER_CATEGORY_ID = 3L;
    private static final long EQUIPMENT_ID = 50L;
    private static final int VERSION = 4;

    private final EquipmentMapper equipmentMapper = mock(EquipmentMapper.class);
    private final CategoryMapper categoryMapper = mock(CategoryMapper.class);
    private final ChangeHistoryMapper changeHistoryMapper = mock(ChangeHistoryMapper.class);
    private final LoanRequestMapper loanRequestMapper = mock(LoanRequestMapper.class);
    private final EquipmentService service =
            new EquipmentService(equipmentMapper, categoryMapper, changeHistoryMapper, loanRequestMapper);

    @BeforeEach
    void setUp() {
        Category category = new Category();
        category.setId(CATEGORY_ID);
        category.setName("ノートPC");
        when(categoryMapper.findById(CATEGORY_ID)).thenReturn(category);
        Category projector = new Category();
        projector.setId(OTHER_CATEGORY_ID);
        projector.setName("プロジェクター");
        when(categoryMapper.findById(OTHER_CATEGORY_ID)).thenReturn(projector);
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

    // ---- 編集（U-35） ----

    /** DB にある編集前の備品（PC-0001 / ThinkPad / ノートPC / 利用可能 / 備考なし / version 4） */
    private Equipment current() {
        Equipment e = new Equipment();
        e.setId(EQUIPMENT_ID);
        e.setAssetNumber("PC-0001");
        e.setName("ThinkPad");
        e.setCategoryId(CATEGORY_ID);
        e.setCategoryName("ノートPC");
        e.setStatus(EquipmentStatus.AVAILABLE);
        e.setVersion(VERSION);
        return e;
    }

    private void givenCurrent(Equipment e) {
        when(equipmentMapper.findByIdForUpdate(EQUIPMENT_ID)).thenReturn(e);
        when(equipmentMapper.update(any())).thenReturn(1);
    }

    private void givenLoanCounts(int lent, int pending) {
        when(loanRequestMapper.countByEquipmentIdAndStatuses(EQUIPMENT_ID, List.of(LoanRequestStatus.LENT)))
                .thenReturn(lent);
        when(loanRequestMapper.countByEquipmentIdAndStatuses(EQUIPMENT_ID, LoanRequestStatus.beforeLending()))
                .thenReturn(pending);
    }

    @Test
    @DisplayName("変わった項目だけを、1項目1行で変更履歴に記録する。カテゴリは名前、状態はコードで残す（BR-18）")
    void updateRecordsEachChangedField() {
        givenCurrent(current());
        givenLoanCounts(0, 0);

        EquipmentUpdateResult result = service.update(EQUIPMENT_ID, VERSION, "pc-0001", "ThinkPad X1",
                OTHER_CATEGORY_ID, EquipmentStatus.IN_REPAIR, " 画面割れ ", ADMIN_ID);

        assertThat(result.changed()).isTrue();
        assertThat(result.needsContact()).isFalse();
        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID, ChangeAction.UPDATE,
                "name", "ThinkPad", "ThinkPad X1", ADMIN_ID);
        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID, ChangeAction.UPDATE,
                "category", "ノートPC", "プロジェクター", ADMIN_ID);
        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID, ChangeAction.UPDATE,
                "status", "AVAILABLE", "IN_REPAIR", ADMIN_ID);
        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID, ChangeAction.UPDATE,
                "note", null, "画面割れ", ADMIN_ID);
        // 資産番号は大文字にそろえると同じなので、変更として記録しない
        verify(changeHistoryMapper, never()).insert(any(), anyLong(), any(), eq("asset_number"), any(), any(), any());

        ArgumentCaptor<Equipment> captor = ArgumentCaptor.forClass(Equipment.class);
        verify(equipmentMapper).update(captor.capture());
        assertThat(captor.getValue().getVersion()).isEqualTo(VERSION);
        assertThat(captor.getValue().getNote()).isEqualTo("画面割れ");
    }

    @Test
    @DisplayName("資産番号を変更でき、変更履歴に残る（BR-23）")
    void updateAssetNumber() {
        givenCurrent(current());

        service.update(EQUIPMENT_ID, VERSION, "pc-0009", "ThinkPad", CATEGORY_ID,
                EquipmentStatus.AVAILABLE, null, ADMIN_ID);

        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID, ChangeAction.UPDATE,
                "asset_number", "PC-0001", "PC-0009", ADMIN_ID);
    }

    @Test
    @DisplayName("何も変わっていなければ、更新も履歴の記録もしない")
    void updateNoChange() {
        givenCurrent(current());

        EquipmentUpdateResult result = service.update(EQUIPMENT_ID, VERSION, "PC-0001", "ThinkPad",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, "", ADMIN_ID);

        assertThat(result.changed()).isFalse();
        verify(equipmentMapper, never()).update(any());
        verify(changeHistoryMapper, never()).insert(any(), anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("画面を開いた後に他の管理者が更新していたら（version 不一致）、エラーにする（NF-32）")
    void updateVersionMismatch() {
        givenCurrent(current());

        assertThatThrownBy(() -> service.update(EQUIPMENT_ID, VERSION - 1, "PC-0001", "別の名前",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(ConcurrentUpdateException.class);
        verify(equipmentMapper, never()).update(any());
    }

    @Test
    @DisplayName("UPDATE で 0 行だった場合も、他の管理者による更新としてエラーにする（二重の防御）")
    void updateZeroRows() {
        givenCurrent(current());
        when(equipmentMapper.update(any())).thenReturn(0);

        assertThatThrownBy(() -> service.update(EQUIPMENT_ID, VERSION, "PC-0001", "別の名前",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(ConcurrentUpdateException.class);
        verify(changeHistoryMapper, never()).insert(any(), anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("存在しない備品は NotFoundException（404）")
    void updateNotFound() {
        assertThatThrownBy(() -> service.update(999L, 0, "PC-0001", "ThinkPad",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getEditView(999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("資産番号が他の備品と重複したらエラー。自分自身と同じなら問題ない（BR-23）")
    void updateDuplicateAssetNumber() {
        givenCurrent(current());
        Equipment other = new Equipment();
        other.setId(99L);
        when(equipmentMapper.findByAssetNumber("PC-0002")).thenReturn(other);
        when(equipmentMapper.findByAssetNumber("PC-0001")).thenReturn(current());

        assertThatThrownBy(() -> service.update(EQUIPMENT_ID, VERSION, "PC-0002", "ThinkPad",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("この資産番号はすでに登録されています");

        service.update(EQUIPMENT_ID, VERSION, "PC-0001", "名前だけ変更", CATEGORY_ID,
                EquipmentStatus.AVAILABLE, null, ADMIN_ID);
        verify(equipmentMapper).update(any());
    }

    @Test
    @DisplayName("貸出中の備品は「修理中」「廃棄」にできない（BR-22）")
    void updateLentCannotBeUnavailable() {
        givenCurrent(current());
        givenLoanCounts(1, 0);

        for (EquipmentStatus status : List.of(EquipmentStatus.IN_REPAIR, EquipmentStatus.DISPOSED)) {
            assertThatThrownBy(() -> service.update(EQUIPMENT_ID, VERSION, "PC-0001", "ThinkPad",
                    CATEGORY_ID, status, null, ADMIN_ID))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("貸出中のため");
        }
        verify(equipmentMapper, never()).update(any());
    }

    @Test
    @DisplayName("貸出中でも、状態以外（名称など）は変更できる（BR-22）")
    void updateLentOtherFields() {
        givenCurrent(current());
        givenLoanCounts(1, 0);

        EquipmentUpdateResult result = service.update(EQUIPMENT_ID, VERSION, "PC-0001", "名称を修正",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID);

        assertThat(result.changed()).isTrue();
    }

    @Test
    @DisplayName("申請中・承認済の申請がある備品を修理中にすると、件数を返して連絡を促す（BR-22）")
    void updatePendingRequestsNeedContact() {
        givenCurrent(current());
        givenLoanCounts(0, 2);

        EquipmentUpdateResult result = service.update(EQUIPMENT_ID, VERSION, "PC-0001", "ThinkPad",
                CATEGORY_ID, EquipmentStatus.IN_REPAIR, null, ADMIN_ID);

        assertThat(result.needsContact()).isTrue();
        assertThat(result.pendingRequestCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("状態を変えない更新では、申請があっても連絡の案内は出さない（BR-22）")
    void updatePendingRequestsWithoutStatusChange() {
        givenCurrent(current());
        givenLoanCounts(0, 2);

        EquipmentUpdateResult result = service.update(EQUIPMENT_ID, VERSION, "PC-0001", "名称を修正",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID);

        assertThat(result.needsContact()).isFalse();
    }

    @Test
    @DisplayName("廃棄にした備品も、利用可能に戻せる（BR-22。誤操作の修正）")
    void updateDisposedBackToAvailable() {
        Equipment disposed = current();
        disposed.setStatus(EquipmentStatus.DISPOSED);
        givenCurrent(disposed);

        EquipmentUpdateResult result = service.update(EQUIPMENT_ID, VERSION, "PC-0001", "ThinkPad",
                CATEGORY_ID, EquipmentStatus.AVAILABLE, null, ADMIN_ID);

        assertThat(result.changed()).isTrue();
        verify(changeHistoryMapper).insert(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID, ChangeAction.UPDATE,
                "status", "DISPOSED", "AVAILABLE", ADMIN_ID);
    }

    // ---- 編集画面（U-34） ----

    @Test
    @DisplayName("編集画面の変更履歴は、項目名・状態を日本語に、日時を日本時間に、操作者なしを「システム」にする（NF-62）")
    void editViewHistories() {
        when(equipmentMapper.findById(EQUIPMENT_ID)).thenReturn(current());
        givenLoanCounts(0, 3);
        ChangeHistory update = new ChangeHistory();
        update.setAction(ChangeAction.UPDATE);
        update.setFieldName("status");
        update.setOldValue("AVAILABLE");
        update.setNewValue("IN_REPAIR");
        update.setOperatorName("情シス 管理者1");
        update.setOperatedAt(OffsetDateTime.of(2026, 12, 18, 1, 30, 0, 0, ZoneOffset.UTC));
        ChangeHistory create = new ChangeHistory();
        create.setAction(ChangeAction.CREATE);
        create.setOperatedAt(OffsetDateTime.of(2026, 12, 17, 15, 0, 0, 0, ZoneOffset.UTC));
        when(changeHistoryMapper.findByTarget(ChangeTargetType.EQUIPMENT, EQUIPMENT_ID))
                .thenReturn(List.of(update, create));

        EquipmentEditView view = service.getEditView(EQUIPMENT_ID);

        assertThat(view.pendingRequestCount()).isEqualTo(3);
        assertThat(view.lent()).isFalse();
        ChangeHistoryView first = view.histories().get(0);
        assertThat(first.operatedAt()).hasToString("2026-12-18T10:30"); // UTC 1:30 → 日本時間 10:30
        assertThat(first.operatorName()).isEqualTo("情シス 管理者1");
        assertThat(first.action()).isEqualTo("変更");
        assertThat(first.field()).isEqualTo("状態");
        assertThat(first.oldValue()).isEqualTo("利用可能");
        assertThat(first.newValue()).isEqualTo("修理中");
        ChangeHistoryView second = view.histories().get(1);
        assertThat(second.operatorName()).isEqualTo("システム");
        assertThat(second.action()).isEqualTo("登録");
        assertThat(second.field()).isNull();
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

package io.github.mnishihara0429.equipmentlending.service;

import io.github.mnishihara0429.equipmentlending.domain.Category;
import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeHistory;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.DateTimes;
import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentField;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.domain.LoanRequestStatus;
import io.github.mnishihara0429.equipmentlending.mapper.CategoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.ChangeHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.EquipmentMapper;
import io.github.mnishihara0429.equipmentlending.mapper.LoanRequestMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 備品管理（F-26）。
 */
@Service
public class EquipmentService {

    private static final String DUPLICATE_ASSET_NUMBER = "この資産番号はすでに登録されています";

    private final EquipmentMapper equipmentMapper;
    private final CategoryMapper categoryMapper;
    private final ChangeHistoryMapper changeHistoryMapper;
    private final LoanRequestMapper loanRequestMapper;

    public EquipmentService(EquipmentMapper equipmentMapper,
                            CategoryMapper categoryMapper,
                            ChangeHistoryMapper changeHistoryMapper,
                            LoanRequestMapper loanRequestMapper) {
        this.equipmentMapper = equipmentMapper;
        this.categoryMapper = categoryMapper;
        this.changeHistoryMapper = changeHistoryMapper;
        this.loanRequestMapper = loanRequestMapper;
    }

    /**
     * 備品を検索する（管理者用。修理中・廃棄も含む）。
     *
     * @param keyword 資産番号・名称の部分一致。空なら絞り込まない
     */
    @Transactional(readOnly = true)
    public List<Equipment> search(String keyword, Long categoryId, EquipmentStatus status) {
        return equipmentMapper.search(toLikePattern(keyword), categoryId, status);
    }

    /**
     * 備品を登録し、変更履歴に記録する（BR-18）。
     *
     * @param operatorId 操作した管理者の id
     * @return 登録した備品の id
     */
    @Transactional
    public long register(String assetNumber, String name, long categoryId, EquipmentStatus status,
                         String note, long operatorId) {
        String normalizedAssetNumber = normalizeAssetNumber(assetNumber);
        // BR-24：画面の選択肢から外していても、送信データを書き換えられる可能性があるためサーバーでも確かめる
        if (status == null || !status.isRegistrable()) {
            throw new BusinessRuleException("status", "登録時の状態は「利用可能」か「修理中」を選んでください");
        }
        findCategory(categoryId);
        // BR-23：資産番号の重複は不可。先に調べて分かりやすいメッセージを出す
        if (equipmentMapper.findByAssetNumber(normalizedAssetNumber) != null) {
            throw new BusinessRuleException("assetNumber", DUPLICATE_ASSET_NUMBER);
        }

        Equipment equipment = new Equipment();
        equipment.setAssetNumber(normalizedAssetNumber);
        equipment.setName(name.strip());
        equipment.setCategoryId(categoryId);
        equipment.setStatus(status);
        equipment.setNote(blankToNull(note));
        try {
            equipmentMapper.insert(equipment);
        } catch (DuplicateKeyException e) {
            // 調べた直後に他の管理者が同じ資産番号を登録した場合も、一意制約で防ぐ（二重の防御。P-9）
            throw new BusinessRuleException("assetNumber", DUPLICATE_ASSET_NUMBER);
        }

        changeHistoryMapper.insert(ChangeTargetType.EQUIPMENT, equipment.getId(), ChangeAction.CREATE,
                null, null, null, operatorId);
        return equipment.getId();
    }

    /**
     * 編集画面（SC-27）に表示する内容を取得する。
     *
     * @throws NotFoundException 備品が存在しない
     */
    @Transactional(readOnly = true)
    public EquipmentEditView getEditView(long id) {
        Equipment equipment = equipmentMapper.findById(id);
        if (equipment == null) {
            throw new NotFoundException("備品が見つかりません：id=" + id);
        }
        return new EquipmentEditView(equipment, isLent(id), countPendingRequests(id), findHistories(id));
    }

    /**
     * 備品を更新し、変わった項目ごとに変更履歴へ記録する（BR-18）。
     *
     * @param version 編集画面を開いたときの version（楽観ロック。NF-32）
     * @throws NotFoundException          備品が存在しない
     * @throws ConcurrentUpdateException  他の管理者が先に更新していた
     * @throws BusinessRuleException      業務ルール違反（資産番号の重複、貸出中の状態変更など）
     */
    @Transactional
    public EquipmentUpdateResult update(long id, int version, String assetNumber, String name, long categoryId,
                                        EquipmentStatus status, String note, long operatorId) {
        // 備品の行をロックしてから調べる。調べてから更新するまでの間に、他の処理（貸出の記録など）が
        // 同じ備品を変更して、調べた結果が古くなるのを防ぐ（貸出の記録でも同じ行をロックする）
        Equipment current = equipmentMapper.findByIdForUpdate(id);
        if (current == null) {
            throw new NotFoundException("備品が見つかりません：id=" + id);
        }
        if (current.getVersion() != version) {
            throw new ConcurrentUpdateException();
        }

        String normalizedAssetNumber = normalizeAssetNumber(assetNumber);
        Category category = findCategory(categoryId);
        Equipment sameAssetNumber = equipmentMapper.findByAssetNumber(normalizedAssetNumber);
        if (sameAssetNumber != null && sameAssetNumber.getId() != id) {
            throw new BusinessRuleException("assetNumber", DUPLICATE_ASSET_NUMBER);
        }

        // BR-22：貸出中の備品は「修理中」「廃棄」に変更できない
        boolean madeUnavailable = status != current.getStatus() && status != EquipmentStatus.AVAILABLE;
        if (madeUnavailable && isLent(id)) {
            throw new BusinessRuleException("status",
                    "貸出中のため「修理中」「廃棄」にはできません。返却を記録するときに「要修理」を選んでください");
        }

        Equipment updated = new Equipment();
        updated.setId(id);
        updated.setVersion(version);
        updated.setAssetNumber(normalizedAssetNumber);
        updated.setName(name.strip());
        updated.setCategoryId(categoryId);
        updated.setStatus(status);
        updated.setNote(blankToNull(note));

        List<FieldChange> changes = diff(current, updated, category);
        if (changes.isEmpty()) {
            return new EquipmentUpdateResult(false, false, 0);
        }

        int count;
        try {
            count = equipmentMapper.update(updated);
        } catch (DuplicateKeyException e) {
            throw new BusinessRuleException("assetNumber", DUPLICATE_ASSET_NUMBER);
        }
        if (count == 0) {
            // 行をロックしているので通常は起きないが、念のため version の条件でも防ぐ（二重の防御。P-9）
            throw new ConcurrentUpdateException();
        }

        for (FieldChange change : changes) {
            changeHistoryMapper.insert(ChangeTargetType.EQUIPMENT, id, ChangeAction.UPDATE,
                    change.field().getFieldName(), change.oldValue(), change.newValue(), operatorId);
        }
        int pendingCount = madeUnavailable ? countPendingRequests(id) : 0;
        return new EquipmentUpdateResult(true, madeUnavailable, pendingCount);
    }

    /** 変更前後で値が違う項目を、画面の並び順で返す */
    private static List<FieldChange> diff(Equipment before, Equipment after, Category newCategory) {
        List<FieldChange> changes = new ArrayList<>();
        addIfChanged(changes, EquipmentField.ASSET_NUMBER, before.getAssetNumber(), after.getAssetNumber());
        addIfChanged(changes, EquipmentField.NAME, before.getName(), after.getName());
        if (!Objects.equals(before.getCategoryId(), after.getCategoryId())) {
            changes.add(new FieldChange(EquipmentField.CATEGORY, before.getCategoryName(), newCategory.getName()));
        }
        addIfChanged(changes, EquipmentField.STATUS, before.getStatus().name(), after.getStatus().name());
        addIfChanged(changes, EquipmentField.NOTE, before.getNote(), after.getNote());
        return changes;
    }

    private static void addIfChanged(List<FieldChange> changes, EquipmentField field, String oldValue, String newValue) {
        if (!Objects.equals(oldValue, newValue)) {
            changes.add(new FieldChange(field, oldValue, newValue));
        }
    }

    /** 変更された1項目 */
    private record FieldChange(EquipmentField field, String oldValue, String newValue) {
    }

    private Category findCategory(long categoryId) {
        Category category = categoryMapper.findById(categoryId);
        if (category == null) {
            throw new BusinessRuleException("categoryId", "カテゴリを選択してください");
        }
        return category;
    }

    private boolean isLent(long equipmentId) {
        return loanRequestMapper.countByEquipmentIdAndStatuses(equipmentId, List.of(LoanRequestStatus.LENT)) > 0;
    }

    private int countPendingRequests(long equipmentId) {
        return loanRequestMapper.countByEquipmentIdAndStatuses(equipmentId, LoanRequestStatus.beforeLending());
    }

    /** 変更履歴を、画面に表示する形（日本語・日本時間）に直して返す */
    private List<ChangeHistoryView> findHistories(long equipmentId) {
        List<ChangeHistoryView> views = new ArrayList<>();
        for (ChangeHistory h : changeHistoryMapper.findByTarget(ChangeTargetType.EQUIPMENT, equipmentId)) {
            EquipmentField field = EquipmentField.fromFieldName(h.getFieldName());
            String fieldLabel = field != null ? field.getLabel() : h.getFieldName();
            String oldValue = field != null ? field.toDisplayValue(h.getOldValue()) : h.getOldValue();
            String newValue = field != null ? field.toDisplayValue(h.getNewValue()) : h.getNewValue();
            String operator = h.getOperatorName() != null ? h.getOperatorName() : "システム";
            views.add(new ChangeHistoryView(DateTimes.toLocal(h.getOperatedAt()), operator,
                    h.getAction().getLabel(), fieldLabel, oldValue, newValue));
        }
        return views;
    }

    /** BR-23：前後の空白を除き、英字を大文字にそろえる（pc-0001 → PC-0001） */
    static String normalizeAssetNumber(String assetNumber) {
        return assetNumber.strip().toUpperCase(Locale.ROOT);
    }

    /**
     * 部分一致検索の LIKE パターンを作る。入力に含まれる % や _ は「任意の文字」ではなく
     * 文字そのものとして探すよう、\ を付けて無効化する（SQL の ESCAPE '\' と対応）。
     */
    static String toLikePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.strip()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}

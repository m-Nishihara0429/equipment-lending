package io.github.mnishihara0429.equipmentlending.domain;

import java.util.List;

/**
 * 申請のステータス（loan_requests.status）。
 * 「延滞」はステータスではなく、貸出中かつ返却予定日を過ぎているという条件で判定する。
 */
public enum LoanRequestStatus {
    PENDING("申請中"),
    APPROVED("承認済"),
    REJECTED("却下"),
    CANCELED("取消"),
    LENT("貸出中"),
    RETURNED("返却済");

    private final String label;

    LoanRequestStatus(String label) {
        this.label = label;
    }

    /** 画面に表示する日本語名 */
    public String getLabel() {
        return label;
    }

    /** まだ受け取り前の申請（申請中・承認済）。BR-22 の案内の対象 */
    public static List<LoanRequestStatus> beforeLending() {
        return List.of(PENDING, APPROVED);
    }
}

package io.github.mnishihara0429.equipmentlending.domain;

/**
 * カテゴリ（categories テーブルの1行）。
 */
public class Category {

    private Long id;
    private String name;
    private int standardLoanDays;
    private int version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    /** 標準貸出日数（BR-05） */
    public int getStandardLoanDays() { return standardLoanDays; }
    public void setStandardLoanDays(int standardLoanDays) { this.standardLoanDays = standardLoanDays; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
}

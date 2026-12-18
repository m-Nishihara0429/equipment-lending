-- =====================================================================
-- V2: カテゴリの初期値
-- 要件定義書 7.3「標準貸出日数の初期値」（Q-3）
-- 管理者はカテゴリ管理（F-27）で変更できる
-- =====================================================================
INSERT INTO categories (name, standard_loan_days) VALUES
    ('ノートPC',       14),
    ('プロジェクター',  3),
    ('モバイルWi-Fi',   7),
    ('その他',          7);

-- 初期データの登録も変更履歴に残す（BR-18。操作者 NULL = システム）
INSERT INTO change_histories (target_type, target_id, action, operator_id)
SELECT 'CATEGORY', id, 'CREATE', NULL FROM categories;

# 進捗・引き継ぎメモ

作業を始めるときはこのファイルを読み、終えるときに更新する。

## 次回の再開ポイント（2026-12-18 終了時点）

Claude に「progress.md を読んで続きから」と伝えればよい。

- **次の作業**：社員向けの備品一覧・検索（F-11、SC-11）と備品詳細・予約状況（F-12、SC-12）。その次に利用申請（F-13〜F-15）。どちらから始めるかはユーザーに確認する
- **完成済み**：ログイン（F-01〜F-03）、備品管理（F-26）。テスト99件すべて合格。最新のコミットは GitHub に push 済み
- **守ること**：下の「実装の決まりごと」（I-1〜I-22）と「今後の実装で忘れずに守ること」
- **ユーザー作業で残っているもの**：Dependabot の有効化（R-S8）
- **PC-A で再開する場合**：Git・PostgreSQL 16 が未インストール。下の「別のPCで作業を再開するには」と README の手順で環境を作る（README の手順どおりにできるかの確認も兼ねる）
- **PC-B で再開する場合**：PC を再起動していたら、PostgreSQL を手動で起動する（下の「PostgreSQL の起動・停止」）

## 現在の状況

| 工程 | 状態 | 成果物 |
|---|---|---|
| 1. 要件定義 | ✅ 完了（v1.9） | [01_requirements.md](01_requirements.md) |
| 2. 設計 | ✅ 完了 | [02_screen_design.md](02_screen_design.md)（画面 v1.0）、[03_database_design.md](03_database_design.md)（DB v1.0）、[04_url_design.md](04_url_design.md)（URL v1.0） |
| 3. 環境構築 | ✅ 完了（PC-B） | PostgreSQL、JDK 25、Git / GitHub、Spring Boot プロジェクト、[README](../README.md) の環境構築手順 |
| 4. 実装 | 🔄 作業中 | テーブル・初期データ、ログイン（F-01〜F-03）、備品管理（F-26）が完成。Must の機能から順に |
| 5. テスト・公開 | 🔄 一部 | 自動テストは機能ごとに作成済み（99件）。結合テスト・README の仕上げは最後に行う |

## 作業の記録

**環境構築（完了）**

1. ✅ PostgreSQL：専用のデータベースとユーザーを作成（PC-B）
2. ✅ JDK 25：Eclipse Temurin 25.0.5.1 を `%USERPROFILE%\dev\tools\jdk25` に展開（チェックサム照合済み）。JAVA_HOME は JDK 21 のまま（他の用途で使っているため変更しない）。このプロジェクトで JDK 25 を使う方法は手順4で決める
3. 🔄 Git / GitHub
   - ✅ `git init`、.gitignore・.gitattributes を作成、最初のコミット
   - ✅ GitHub に公開リポジトリ https://github.com/m-Nishihara0429/equipment-lending を作成
   - ✅ 最初の push（ユーザーが VS Code のターミナルで実行。Claude のシェルからは GitHub のログイン画面を出せないため、初回の認証はユーザーが行う）
   - ⬜ Dependabot を有効化（R-S8）：GitHub の Settings → Advanced Security（または Code security）→ Dependabot alerts を Enable（ユーザー作業）
   - コミットの名前・メールはリポジトリ単位の設定（`git config --local`）。メールは GitHub の noreply アドレス（公開リポジトリで本物のアドレスを出さないため）。**別のPCで clone したときも同じ設定をする**
4. ✅ Spring Boot プロジェクトを作成し、データベースにつながることを確認（`mvnw test` 成功）
5. ✅ README に別PCでの環境構築手順を書く（NF-51）。PC-A で環境を作るときに手順どおりにできるか確かめ、違っていたら直す

**実装**

1. ✅ テーブル作成：`src/main/resources/db/migration/V1__create_tables.sql`（7テーブル・制約・インデックス）。制約の動作を10パターンで確認済み
2. ✅ 初期データ：カテゴリの初期値は `V2__insert_initial_categories.sql`。最初の管理者2名は起動時に `InitialAdminService` が作る（管理者が1人もいないときだけ。値は環境変数 `EQL_INITIAL_ADMIN1_*`・`EQL_INITIAL_ADMIN2_*`）
3. ✅ ログイン機能（3つに分けて実装）
   - ✅ 3-1 ログイン・ログアウト（F-01、F-02）、ログイン後の振り分け（D-2）、`/admin/**` は管理者のみ（NF-03）。社員の備品一覧・管理者トップは仮の画面
   - ✅ 3-2 パスワード変更（F-03）と初回ログイン時の変更強制（BR-21）、パスワードの条件（NF-08、現在と同じも不可）。変更は変更履歴に値なしで記録（BR-18）
   - ✅ 3-3 5回失敗で15分ロック（NF-07）、ログイン履歴の記録（NF-63）
   - 既知の制約：ロックの案内は存在するアカウントにだけ出るため、5回試せばそのメールアドレスが登録済みか推測できる（SC-01 でロックの表示を決めたことによる。社内システムのため許容）
4. ✅ 備品管理（F-26）。要件定義書 v1.6 で BR-22（状態変更の制限）・BR-23（資産番号の形式）を決定
   - ✅ 4-1 備品管理一覧（SC-26、キーワード・カテゴリ・状態で検索）と備品の登録（SC-27 の登録部分、U-31〜U-33）。登録は変更履歴に CREATE で記録（BR-18）。登録時の状態は利用可能・修理中のみ（BR-24）
   - ✅ 4-2 備品の編集（U-34・U-35）：BR-22 の状態変更の制限と申請者への連絡の案内（編集画面を開いたときと保存後）、楽観ロック（NF-32）、項目ごとの変更履歴（BR-18）、編集画面での変更履歴の表示（NF-62）。廃棄からも戻せる
5. ⬜ 次の機能を決める ← 次はここ（候補：社員の備品一覧・検索 F-11、備品詳細・予約状況 F-12 → 利用申請 F-13〜F-15）

### 実装の決まりごと

| No | 内容 | 決定 |
|---|---|---|
| I-1 | パッケージ構成（NF-41） | 役割ごと：`domain`（データの形）、`mapper`（DBアクセス）、`service`（業務ロジック）、`config`（設定）。画面を作るときに `controller` を追加 |
| I-2 | MyBatis の SQL | XML ファイル（`src/main/resources/mapper/*.xml`）に書く |
| I-3 | 最初の管理者（BR-17） | 管理者が1人もいなければ、起動時に環境変数の値で2名作る。初回ログイン時にパスワード変更を強制（BR-21）。値が足りなければ起動を止める |
| I-4 | パスワードのハッシュ化 | BCrypt（NF-01） |
| I-5 | ログイン中のユーザー | `security.LoginUser`（id・氏名・権限を持つ）。コントローラーでは `@AuthenticationPrincipal LoginUser` で受け取る |
| I-6 | 画面の共通部品 | ヘッダーは `templates/fragments/header.html`。CSS は `static/css/style.css` |
| I-7 | コントローラーのテスト | MockMvc ＋ Spring Security Test。ユーザー検索はモックに差し替え、DB のデータに依存させない |
| I-8 | 業務ルール違反の伝え方 | サービスが `BusinessRuleException(項目名, メッセージ)` を投げ、コントローラーが該当項目のエラーとして画面に表示（NF-22） |
| I-9 | パスワードの条件 | `domain.PasswordPolicy` に1か所でまとめる（NF-08） |
| I-10 | 完了メッセージ | `addFlashAttribute("message", ...)` でリダイレクト先に渡し、`fragments/header :: flash` で表示 |
| I-11 | DB を使うテスト | `@SpringBootTest` ＋ `@Transactional` で、テストごとに ROLLBACK してデータを残さない（開発用DBをそのまま使う） |
| I-12 | 型変換エラーのメッセージ | `src/main/resources/messages.properties` の `typeMismatch.項目名` に日本語で書く（送信データを書き換えられたときに英語の技術的なメッセージを出さないため。NF-22） |
| I-13 | エラー画面 | 403・404 は `templates/error/403.html`・`404.html`。それ以外（400、500 など）は共通の `templates/error.html`。例外の内容は画面に出さない |
| I-14 | 選択肢の値のチェック | 画面の選択肢から外した値も、送信データを書き換えれば送れるため、サービスでも必ず確かめる（例：BR-24） |
| I-15 | 更新の流れ（楽観ロック） | 編集画面は version を隠し項目で持つ。更新時は `SELECT ... FOR UPDATE` で行をロック → version を照合 → `UPDATE ... WHERE version = ?`。不一致は `ConcurrentUpdateException` を投げ、編集画面に戻して `errorMessage` を表示（NF-32） |
| I-16 | 備品の行ロック | 備品の状態に関わる処理（備品の編集、**今後作る貸出の記録・返却の記録**）は、最初に備品の行を `FOR UPDATE` でロックする。調べてから更新するまでの間に他の処理が割り込み、BR-22 のチェックが古くなるのを防ぐ |
| I-17 | 変更履歴の記録・表示 | 変わった項目だけを1項目1行で記録。項目名はDBの列名（`asset_number` など）。カテゴリは id でなくその時点の名前、状態はコードで記録し、表示時に日本語に直す |
| I-18 | 日時の表示 | DB の日時（timestamptz）は UTC で届くため、`domain.DateTimes.toLocal` で日本時間に直して表示する |
| I-19 | 見つからないデータ | サービスが `NotFoundException` を投げると 404 の画面になる |
| I-20 | メッセージの種類 | flash の `message`（完了・青）、`warningMessage`（注意・黄）、`errorMessage`（失敗・赤） |
| I-21 | 利用者向けの文 | 画面に表示する文に要件の番号（BR-xx など）を書かない。対応づけは HTML のコメントに書く |
| I-22 | 選べない選択肢 | 業務ルールで選べない選択肢は `disabled` にして最初から選べなくする。サーバーのチェックは残す（I-14） |

**今後の実装で忘れずに守ること**

- 承認（F-21）・貸出の記録（F-22）：備品が「利用可能」でなければ拒否する（BR-25）。備品の行を最初にロックしてから確かめる（I-16）

### PC-B の開発用データ

- 管理者：`admin1@example.com`（情シス 管理者1）、`admin2@example.com`（情シス 管理者2）
- 初期パスワードはユーザー環境変数に保存済み。確認するときは PowerShell で `[Environment]::GetEnvironmentVariable("EQL_INITIAL_ADMIN1_PASSWORD","User")`
- 現在、テストは開発用DBに対して実行している。テスト用のDBを分けるかは、データを書き込むテストを作るときに決める

### 開発の基本操作（PC-B）

- VS Code のターミナルは `.vscode/settings.json` により JDK 25 が使われる（このファイルは PC ごとに作る。Git には入れない）
- テスト：`.\mvnw.cmd test`　起動：`.\mvnw.cmd spring-boot:run`
- DB の接続情報は環境変数 `EQL_DB_*` から読む。**VS Code をすべてのウィンドウを閉じて開き直さないと環境変数が反映されない**
- 実際の画面での確認：admin1 は初期パスワードのまま（ログインするとパスワード変更画面に移動する）。Claude が確認するときは、一時的な管理者を DB に作って操作し、終わったら関連データごと削除している
- PC-B のカテゴリの id は 3〜6（1・2 ではない）。テストや確認で id を決め打ちしない

### 環境構築の決定事項（2026-12-18）

| No | 内容 | 決定 |
|---|---|---|
| E-1 | JDK 25 の入れ方 | 管理者権限のいらない zip 版をユーザーフォルダに置く。既存の JDK 21・24 や JAVA_HOME は変更しない |
| E-2 | PostgreSQL の用意 | 各PCに直接入れる（16系）。Docker は使わない（PC-B では管理者権限がなく入れられないため） |
| E-3 | GitHub | 公開（Public）リポジトリで作る |
| E-4 | Mailpit（ダミーメールサーバー） | メール機能（F-31〜35）の実装時に用意する |
| E-6 | Spring Boot のバージョン | 4.1.3（4.2.0 が最新だが、MyBatis の Spring Boot 用ライブラリが 4.1 系までしか対応していないため。対応したら上げる） |
| E-7 | データベースアクセス | MyBatis（SQL を自分で書く）。テーブルの作成・変更は Flyway（`src/main/resources/db/migration` に番号付き SQL を置く） |
| E-8 | Lombok | 使わない。値を運ぶだけのクラスは Java の record で書く |
| E-9 | パッケージ名 | `io.github.mnishihara0429.equipmentlending` |
| E-5 | DB の接続情報 | Windows のユーザー環境変数 `EQL_DB_URL`、`EQL_DB_USERNAME`、`EQL_DB_PASSWORD` に保存し、アプリはそこから読む（NF-52）。PostgreSQL 管理者（postgres）のパスワードは `EQL_PG_SUPERUSER_PASSWORD` |

### PostgreSQL の起動・停止（PC-B）

Windows サービスとして登録していない（管理者権限がないため）ので、**PC を再起動したら手動で起動する**。

```powershell
# 起動
& "$env:USERPROFILE\dev\tools\pgsql\bin\pg_ctl.exe" -D "$env:USERPROFILE\dev\data\equipment-lending\pgdata" -l "$env:USERPROFILE\dev\data\equipment-lending\postgresql.log" start
# 状態確認
& "$env:USERPROFILE\dev\tools\pgsql\bin\pg_ctl.exe" -D "$env:USERPROFILE\dev\data\equipment-lending\pgdata" status
# 停止
& "$env:USERPROFILE\dev\tools\pgsql\bin\pg_ctl.exe" -D "$env:USERPROFILE\dev\data\equipment-lending\pgdata" stop
```

- データ：`%USERPROFILE%\dev\data\equipment-lending\pgdata`（プロジェクトの外。Git に入れない）
- データベース名・ユーザー名：`equipment_lending`（アプリ専用。postgres はアプリから使わない）
- 文字コード UTF8、ロケール C。拡張機能 btree_gist（DB-1 の排他制約で使う）はアプリ用ユーザーで作成できることを確認済み

## 別のPCで作業を再開するには

### 初めてのPCで

1. `git clone https://github.com/m-Nishihara0429/equipment-lending.git`
2. clone したフォルダで、コミットの名前とメールを設定する（noreply アドレスを使う）
   ```
   git config --local user.name "m-Nishihara0429"
   git config --local user.email "297765854+m-Nishihara0429@users.noreply.github.com"
   ```
3. VS Code で **`equipment-lending` フォルダを開いてから** Claude Code を起動し、「progress.md を読んで続きから」と伝える
   - フォルダ直下の `CLAUDE.md` が自動で読み込まれ、ルールと決定事項が引き継がれる
4. JDK 25・PostgreSQL 16 などの用意は、下の「各PCに必要なソフト」と [README](../README.md) の手順に従う
5. ユーザー環境変数（`EQL_DB_*`・`EQL_INITIAL_ADMIN*`）を設定したら、**VS Code のウィンドウをすべて閉じて開き直す**（開き直さないと環境変数が反映されない）

### 毎回の作業

- 始める前に `git pull`、終わったら `git commit` と `git push`
- 2台のPCで同時に同じファイルを変更しないよう、作業を終えたら必ず push する

### 各PCに必要なソフト

| ソフト | 用途 | PC-A（2026-12-17 に作業） | PC-B（2026-12-18 時点） |
|---|---|---|---|
| JDK 25 | Java の実行・コンパイル | ✅ インストール済み | ✅ Temurin 25.0.5.1（`dev\tools\jdk25`。JAVA_HOME は 21 のまま） |
| Git | ソース管理・GitHub との同期 | ❌ 未インストール | ✅ 2.56（`dev\tools\git`） |
| PostgreSQL 16 | データベース | ❌ 未インストール | ✅ 16.10（`dev\tools\pgsql`）。専用DB作成済み |
| VS Code ＋ Java 拡張機能 | 開発 | — | — |

※ PC-B は管理者権限がなく、Docker・WSL は使えない。

※ Maven は Maven Wrapper（mvnw）を使うためインストール不要。

## 作業ログ

### 2026-12-17

- 題材を決定：社内SE向けの業務システムとして「備品貸出管理システム」、Java（Spring Boot）で開発
- 要件定義書を作成し、v1.0 で確定
  - 予約と即日利用を「利用開始日〜返却予定日」を持つ1つの申請に統合
  - 申請 → 管理者承認 → 受け渡し → 返却 の流れ。期限切れはメールで通知
  - 標準貸出日数を超える申請は理由必須（上限90日）
  - 職務分掌：自分の申請の承認・却下・貸出記録・返却記録は不可、管理者は常に2名以上
- データベースを MySQL から PostgreSQL に変更

### 2026-12-18

- 設計に着手。画面設計書（画面一覧・画面遷移図）v0.2 を作成（全17画面）
- 決定：利用申請に確認画面を設ける（D-1）／ログイン後は社員＝備品一覧、管理者＝貸出状況一覧（D-2）／貸出記録は申請詳細のボタンで行い、返却記録のみ専用画面（D-3）
- 要件定義書を v1.1 に更新：申請を含むすべてのステータス変更について「どのアカウントが・いつ」を操作履歴テーブルに記録する（BR-11、NF-61）。履歴は追加のみ。管理者用申請詳細で履歴を表示、本人用は操作者名なし
- 監査・セキュリティの観点でレビューし、要件定義書を v1.2 に更新（13章にレビュー記録）
  - 追加：マスタ変更履歴（BR-18）、物理削除禁止（BR-19）、自分の権限変更禁止（BR-20）、初回パスワード変更強制（BR-21）、ログインロック 5回/15分（NF-07）、パスワード8文字以上（NF-08）、セッション30分（NF-09）、予約者名の非表示（NF-10）、状態遷移の検証と楽観ロック（NF-32）、変更履歴・ログイン履歴（NF-62・63）
  - F-03 パスワード変更を Should → Must に変更（強制変更に必要なため）
  - 低の4件（R-A6、R-S6〜S8）は実装方針として該当工程で対応
- 画面設計書を v0.4 に更新。確認事項 D-4 が残っている
- D-4 を決定（変更履歴は編集画面に表示、ログイン履歴画面 SC-31 を追加）。要件定義書 v1.3（F-20 追加）、画面設計書 v1.0 で確定
- データベース設計書 v0.1 を作成（users、categories、equipment、loan_requests、loan_request_histories、change_histories、login_histories）
- DB-1〜DB-5 を決定しデータベース設計書 v1.0 で確定（二重受付は排他制約、システム操作者は NULL、変更履歴は1項目1行、備品は5項目、利用日数は両端を含める）。要件定義書 v1.4 に「利用日数」の定義を追加
- URL設計書 v0.1 を作成（42本）
- U-1〜U-3 を決定しURL設計書 v1.0 で確定（GET/POST のみ、確認画面は隠し項目、他人の申請は 404）。**設計工程が完了**
- 環境構築に着手（PC: PC-B）。決定事項 E-1〜E-5 を記録
- PostgreSQL 16 で専用のデータベースとアプリ用ユーザー `equipment_lending` を作成。接続情報はユーザー環境変数に保存
- JDK 25（Temurin 25.0.5.1）の zip を公式チェックサムと照合し、`dev\tools\jdk25` に展開
- Spring Boot プロジェクトを作成（E-6〜E-9 を決定）。JDK 25 で `mvnw test` が成功し、PostgreSQL への接続と Flyway の動作を確認
- README に開発環境の作り方（必要なソフト、DB作成、環境変数、JDK 設定、起動、トラブル対処）を記載。`spring-boot:run` で起動し 8080 番で応答することを確認。**環境構築が完了**
- 実装に着手。`V1__create_tables.sql` でDB設計どおりに7テーブルを作成。重複期間の拒否（排他制約）、90日上限、却下理由・返却状態の必須、使用中カテゴリの削除拒否など10パターンを確認（確認はロールバックしデータは残していない）
- 初期データを実装：カテゴリ4件（V2）、最初の管理者2名（起動時に作成、変更履歴も記録）。設定値チェックの単体テスト5件を追加。環境変数が足りないときは原因を示して起動が止まることを確認
- ログイン・ログアウトを実装（ログイン画面、DBのユーザーで認証、権限による振り分け、/admin の制限、403・404 画面、共通ヘッダー・CSS）。テスト計21件合格。実際に起動し admin1 でログインできることを確認
- パスワード変更を実装（SC-02、変更の強制フィルター、楽観ロック付きの更新、変更履歴）。要件定義書 v1.5（NF-08・BR-18 を追記）。テスト計35件合格。実際の起動で、初回ログイン時の変更画面への誘導と他画面の制限を確認（DB のパスワードは変更していない）
- ログインの安全対策を実装（5回失敗で15分ロック、ログイン履歴の記録）。テスト計48件合格（失敗回数の SQL は実DBでロールバック付きで確認）。一時ユーザーで実際に5回失敗→ロック→正しいパスワードでも拒否、履歴 SUCCESS>FAILURE×5>LOCKED を確認し、一時ユーザーと履歴は削除。**ログイン機能（F-01〜F-03）が完成**
- Git 管理を開始し最初のコミット。GitHub に公開リポジトリを作成。公開に備え、progress.md のコンピューター名を「PC-A／PC-B」に置き換え、コミットのメールを noreply アドレスにした
- 備品管理に着手。要件定義書 v1.6：BR-22（貸出中の備品は修理中・廃棄にできない。申請中・承認済の申請があれば件数を示して連絡を促す）、BR-23（資産番号は英数字・ハイフン20文字以内、大文字で保存、重複不可、登録後も変更可・履歴に記録）
- 4-1 を実装：備品管理一覧（検索。% _ は文字として検索）、備品の登録（資産番号の大文字化、重複チェック＋一意制約、変更履歴）。ヘッダーに「備品管理」を追加。テスト計64件合格（検索・登録の SQL は実DBでロールバック付きで確認）
- 4-1 をレビューし、指摘5件を修正。要件定義書 v1.7：BR-24（登録時の状態は利用可能・修理中のみ）を追加、BR-23 に「ハイフンだけは不可」を明記。型変換エラーの日本語メッセージ（messages.properties）、共通エラー画面（error.html）を追加し、テストはメッセージごとに確かめる形に強化。テスト計70件合格
- 4-2 を実装：備品の編集（行ロック＋楽観ロック、項目ごとの変更履歴、貸出中は修理中・廃棄に不可、申請中・承認済の件数の案内）、編集画面の変更履歴の表示。要件定義書 v1.8（BR-22 に案内のタイミングと廃棄からの戻しを追記）。テスト計97件合格。実際に起動して、一時的な管理者で登録→編集→古い version での更新拒否→貸出中の廃棄拒否→返却後の廃棄と連絡の案内、変更履歴（日本時間）を確認し、一時データはすべて削除。**備品管理（F-26）が完成**
- 4-2 をレビューし、指摘4件を修正。要件定義書 v1.9：BR-25（承認・貸出の記録のときも備品が利用可能でなければ拒否）を追加し F-21・F-22 に追記。登録画面の文から要件番号を削除、貸出中は「修理中」「廃棄」を選べないように、更新時の入力エラーのテストを追加。テスト計99件合格

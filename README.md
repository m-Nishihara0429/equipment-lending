# 備品貸出管理システム

社内の共用備品（ノートPC、プロジェクターなど）の予約・貸出・返却を管理するWebアプリケーションです。
社員がブラウザから空き状況を確認して申請し、情報システム部の管理者が承認・受け渡し・返却を記録します。

> 開発中です。要件定義・設計・環境構築が完了し、実装に取りかかる段階です。

## 主な特徴

- 予約と即日利用を同じ申請フローで扱い、期間の重複による二重貸出を防止（PostgreSQL の排他制約で同時申請にも対応）
- 申請 → 承認 → 貸出 → 返却 のステータス管理と、返却期限切れのメール通知
- 職務分掌：申請者本人は自分の申請を承認・貸出記録・返却記録できない
- 監査：すべての操作・マスタ変更・ログインを履歴として記録

## 技術構成

Java 25 / Spring Boot 4.1 / Spring Security / Thymeleaf / MyBatis / Flyway / PostgreSQL 16

## ドキュメント

| 文書 | 内容 |
|---|---|
| [要件定義書](docs/01_requirements.md) | 背景・業務ルール・機能要件・非機能要件・監査／セキュリティレビュー記録 |
| [画面設計書](docs/02_screen_design.md) | 画面一覧・画面遷移図 |
| [データベース設計書](docs/03_database_design.md) | ER図・テーブル定義・制約 |
| [URL設計書](docs/04_url_design.md) | URL一覧・権限・エラー時の扱い |
| [進捗メモ](docs/progress.md) | 開発の進捗と次の作業 |

## 開発環境の作り方

Windows を前提に書いています（Mac / Linux はコマンドを読み替えてください）。

### 1. 必要なソフト

| ソフト | バージョン | 入手先・備考 |
|---|---|---|
| JDK | 25 | [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25)。管理者権限がない場合は zip 版を任意のフォルダに展開すればよい |
| PostgreSQL | 16 | [公式のダウンロードページ](https://www.postgresql.org/download/windows/)。インストーラー版、または zip 版（管理者権限不要） |
| Git | 最新 | [Git for Windows](https://gitforwindows.org/) |

Maven は同梱の Maven Wrapper（`mvnw`）を使うため、インストール不要です。

### 2. ソースコードを取得する

```powershell
git clone https://github.com/m-Nishihara0429/equipment-lending.git
cd equipment-lending
```

### 3. データベースを作る

PostgreSQL の管理者ユーザー（postgres）で接続し、アプリ専用のユーザーとデータベースを作ります。
`<パスワード>` は自分で決めた値に置き換えてください。

```powershell
psql -h localhost -U postgres -d postgres
```

```sql
CREATE ROLE equipment_lending LOGIN PASSWORD '<パスワード>';
CREATE DATABASE equipment_lending OWNER equipment_lending ENCODING 'UTF8';
```

テーブルは、アプリの起動時に Flyway が自動で作成します（`src/main/resources/db/migration` の SQL）。

### 4. 環境変数を設定する

データベースの接続情報はソースコードに書かず、環境変数から読みます。

| 環境変数 | 値の例 |
|---|---|
| `EQL_DB_URL` | `jdbc:postgresql://localhost:5432/equipment_lending` |
| `EQL_DB_USERNAME` | `equipment_lending` |
| `EQL_DB_PASSWORD` | 手順3で決めたパスワード |
| `EQL_INITIAL_ADMIN1_EMAIL` | 最初の管理者1のメールアドレス（例：`admin1@example.com`） |
| `EQL_INITIAL_ADMIN1_NAME` | 最初の管理者1の氏名 |
| `EQL_INITIAL_ADMIN1_PASSWORD` | 最初の管理者1の初期パスワード（8文字以上） |
| `EQL_INITIAL_ADMIN2_EMAIL` / `_NAME` / `_PASSWORD` | 最初の管理者2（管理者1とは別のメールアドレス） |

最初の管理者は、**管理者が1人も登録されていないときだけ** アプリの起動時に2名作られます（有効な管理者は常に2名以上必要なため）。
初回ログイン時にパスワードの変更を求められます。管理者が登録された後は、`EQL_INITIAL_ADMIN*` の値は使われません。

PowerShell で、Windows のユーザー環境変数として保存する場合（`EQL_INITIAL_ADMIN*` も同じ書き方）：

```powershell
[Environment]::SetEnvironmentVariable("EQL_DB_URL", "jdbc:postgresql://localhost:5432/equipment_lending", "User")
[Environment]::SetEnvironmentVariable("EQL_DB_USERNAME", "equipment_lending", "User")
[Environment]::SetEnvironmentVariable("EQL_DB_PASSWORD", "<パスワード>", "User")
```

設定後は、**VS Code などのエディタやターミナルをすべて閉じてから開き直してください**（開いたままのウィンドウには反映されません）。

### 5. JDK 25 を使うように設定する

`JAVA_HOME` が JDK 25 を指している必要があります。

```powershell
java -version   # 25 と表示されれば OK
```

PC 全体の `JAVA_HOME` を変えたくない場合は、VS Code のワークスペース設定 `.vscode/settings.json`（Git の管理対象外）で、このプロジェクトのターミナルだけ JDK 25 を使うようにできます。

```json
{
  "terminal.integrated.env.windows": {
    "JAVA_HOME": "<JDK 25 のフォルダ>",
    "PATH": "<JDK 25 のフォルダ>\\bin;${env:PATH}"
  }
}
```

### 6. テストと起動

```powershell
.\mvnw.cmd test              # テスト（BUILD SUCCESS と表示されれば OK）
.\mvnw.cmd spring-boot:run   # 起動
```

起動したら、ブラウザで http://localhost:8080 を開きます。

※ 現在は画面の実装前のため、Spring Security の標準ログイン画面が表示されます。

### うまくいかないとき

| 症状 | 原因と対処 |
|---|---|
| `Could not resolve placeholder 'EQL_DB_URL'` | 環境変数が読み込まれていない。手順4の後、エディタ・ターミナルをすべて閉じて開き直す |
| `最初の管理者2名を作成しようとしましたが、設定に問題があります` | `EQL_INITIAL_ADMIN*` が未設定または条件を満たしていない。メッセージに出ている環境変数を設定する |
| `Connection to localhost:5432 refused` | PostgreSQL が起動していない。サービス、または `pg_ctl start` で起動する |
| `password authentication failed` | `EQL_DB_PASSWORD` と手順3で設定したパスワードが一致していない |
| `release version 25 not supported` | JDK 25 以外で実行されている。`java -version` と `JAVA_HOME` を確認する |

## 本番環境で使う場合の注意

- 通信内容を守るため、必ず HTTPS で公開してください（ログイン時のパスワードを盗み見られないようにするため）
- データベースのパスワードなどは、環境変数またはサーバーの秘密情報管理の仕組みで渡してください

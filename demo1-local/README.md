# Demo1 Local

Cloud heavyからEdge heavyへ寄せるための、Apache Pekko Typed Actor最小サンプル。

## 構成

```text
Cloud Actor
  ↓ ジョブ指令
EdgeNode Actor
  ↓ デバイスへ処理依頼
DeviceActor
  ↓ 処理結果
EdgeNode Actor
  ↓ 結果返却
Cloud Actor
```

## 必要なもの

- Java 17以上（OpenJDK系を推奨：Eclipse Temurin / Amazon Corretto など）
- Maven 3.9以上

## 実行

```bash
cd demo1-local
mvn clean compile exec:java
```

---

## 🔧 Dockerでの実行（Maven未インストール環境向け）

ローカルにMavenが入っていない場合でも、Dockerを使って実行できる。

```bash
docker run --rm -v ${PWD}:/app -w /app maven:3.9-eclipse-temurin-17 mvn clean compile exec:java
```

### 何をしているか

このコマンドは、プロジェクト用のコンテナを作っているのではなく、  
**MavenとJavaが入った一時的な実行環境を借りているだけ**

```text
maven:3.9-eclipse-temurin-17
  → Maven + Java17 が入った公式Dockerイメージ

-v ${PWD}:/app
  → ローカルのプロジェクトフォルダをコンテナ内にマウント

-w /app
  → 作業ディレクトリをプロジェクトに設定

mvn clean compile exec:java
  → コンテナ内のMavenでビルド＆実行

--rm
  → 実行後にコンテナを自動削除
```

### イメージ

```text
ローカルPC
  └─ demo1-local（Mavenなし）

Dockerコンテナ（実行時のみ存在）
  └─ Maven + Java入り環境
        ↓
     プロジェクトをマウントして実行
        ↓
     実行後は削除
```

### ポイント

- プロジェクトにDockerfileは不要
- コンテナは一時的に起動して消える
- `target/` フォルダなどのビルド成果物はローカルに残る

---

## 見るポイント

- Cloudは実処理をせず、Edgeに命令するだけ
- EdgeNodeがDeviceActorを管理する
- DeviceActorが実処理を担当する
- Cloudへは結果だけ返す
- 実案件ではEdgeNodeにLocalDB/LocalQueueを追加する

---

## 次に拡張するなら

1. EdgeNodeを別プロセスに分ける
2. HTTPでCloudからEdgeへ指令を送る
3. LocalDBにジョブ状態を保存する
4. Pekko Cluster / Cluster Shardingを導入する
5. 通信断時の再送処理をCloudSyncActorとして追加する

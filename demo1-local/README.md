# Demo1 Local

Cloud heavyからEdge heavyへ寄せるための、Apache Pekko Typed Actor最小サンプル。

---

## ⚠️ このデモの前提（最重要）

このdemo1-localでは、Cloud / Edge / Device は**実際に別の環境として存在しているわけではありません**。

すべて **1つのJavaアプリケーション（1プロセス / 同一JVM）内で動作するActor** です。

    1つのJavaアプリ（ActorSystem）

      CloudActor（Cloudの役割）
            ↓
      EdgeNodeActor（Edgeの役割）
            ↓
      DeviceActor（Deviceの役割）

    物理的には1つ（1プロセス）
    論理的には Cloud / Edge / Device に分かれている

---

## 構成（役割ベース）

    Cloud Actor
      ↓ ジョブ指令
    EdgeNode Actor
      ↓ デバイスへ処理依頼
    DeviceActor
      ↓ 処理結果
    EdgeNode Actor
      ↓ 結果返却
    Cloud Actor

---

## 必要なもの

- Java 17以上（OpenJDK系を推奨：Eclipse Temurin / Amazon Corretto など）
- Maven 3.9以上

---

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

---

## 見るポイント

- Cloudは実処理をせず、Edgeに命令するだけ（司令塔）
- EdgeNodeがDeviceActorを管理する（中間管理）
- DeviceActorが実処理を担当する（実行担当）
- Actor同士はメッセージでやり取りする（関数呼び出しではない）
- **すべて同一プロセス内で動作している（分散していない）**

---

## このデモでやっていないこと

- CloudとEdgeのネットワーク通信
- プロセス分離（別Javaプロセス）
- 実デバイスとの接続
- 永続化（DB / Queue）
- 通信断・再送制御

👉 これらは次のデモ（demo2）で扱う

---

## 次に拡張するなら

1. EdgeNodeを別プロセスに分ける
2. HTTPでCloudからEdgeへ指令を送る
3. LocalDBにジョブ状態を保存する
4. Pekko Cluster / Cluster Shardingを導入する
5. 通信断時の再送処理をCloudSyncActorとして追加する
# Demo3 Edge Local Store

Cloud heavyからEdge heavyへ寄せるために、**車両内Edgeが自律的に処理し、結果をLocal Outboxに保存してからCloudへ同期する** サンプルです。

---

## このデモの位置づけ

このdemo3では、Edge複数台クラスタではなく、**車両ごとに独立したEdgeが1台ずつ動く構成**を想定します。

```text
Cloud
  ├─ Vehicle A の Edge
  ├─ Vehicle B の Edge
  └─ Vehicle C の Edge
```

Edge同士が協調して1つの処理を分散実行するのではなく、各車両のEdgeが自分の車両内だけで処理します。

```text
車両内Edge
  ├─ EdgeNode
  ├─ JobActor
  ├─ DeviceActor
  ├─ LocalStore（簡易LocalDB / LocalQueue）
  └─ CloudSyncActor
```

---

## demo1 / demo2 との違い

```text
demo1-local
  → 1つのJavaプロセス内で Cloud / Edge / Device の役割をActorで分ける

 demo2-remote
  → Cloud と Edge を別Javaプロセスに分け、Pekko Remoteで通信する

 demo3-edge-local-store
  → Cloudから来たジョブをEdge内で自律処理し、結果をLocal Outboxに保存してからCloud同期する
```

このdemo3の主役は、Cloudとの通信方式ではなく、**Edge側に状態を持たせること**です。

---

## 処理の流れ

```text
Cloudからジョブ指令が来た想定
  ↓
EdgeNode がジョブを受け取る
  ↓
LocalStore に QUEUED を保存
  ↓
JobActor を起動
  ↓
JobActor が RUNNING を保存
  ↓
DeviceActor が車両内処理を実行
  ↓
JobActor が COMPLETED を保存
  ↓
結果を Local Outbox に UNSENT として保存
  ↓
CloudSyncActor が定期的にOutboxを確認
  ↓
Cloudがオンラインなら同期して SENT に更新
  ↓
Cloudがオフラインなら UNSENT のまま残す
```

---

## 必要なもの

- Java 17以上（OpenJDK系を推奨：Eclipse Temurin / Amazon Corretto など）
- Maven 3.9以上

---

## 実行

```bash
cd demo3-edge-local-store
mvn clean compile exec:java
```

Dockerで実行する場合：

```bash
docker run --rm -v ${PWD}:/app -w /app maven:3.9-eclipse-temurin-17 mvn clean compile exec:java
```

---

## Cloudオフラインを試す

PowerShell：

```powershell
$env:CLOUD_ONLINE="false"
mvn clean compile exec:java
```

bash：

```bash
CLOUD_ONLINE=false mvn clean compile exec:java
```

この場合、処理結果は `edge-data/vehicle-001/outbox.tsv` に `UNSENT` のまま残ります。

Cloudオンラインで再実行すると、CloudSyncActorが未送信結果を同期して `SENT` に更新します。

---

## 出力されるファイル

```text
edge-data/vehicle-001/jobs.tsv
edge-data/vehicle-001/outbox.tsv
```

### jobs.tsv

ジョブ状態の履歴です。

```text
timestamp    jobId    deviceId    status    detail
```

### outbox.tsv

Cloudへ送るべき結果のキューです。

```text
status    timestamp    jobId    deviceId    resultText
```

---

## 見るポイント

- Edgeがジョブ状態をLocalStoreに保存している
- Cloudへ即時送信できなくても、Outboxに結果を残せる
- CloudSyncActorが同期責務を分離している
- JobActorが1ジョブのライフサイクルを担当している
- DeviceActorは車両内デバイス処理だけを担当している

---

## このデモでまだやっていないこと

- 実際のCloud API呼び出し
- 実DB（SQLite / PostgreSQLなど）への保存
- 再起動時に未完了ジョブを復旧する処理
- ジョブ失敗時のRetry / Timeout
- Cloudからの設定配布

---

## 次に拡張するなら

1. LocalStoreをTSVではなくSQLiteなどに置き換える
2. CloudSyncActorから実際のHTTP APIへPOSTする
3. JobActorにRetry / Timeoutを追加する
4. 起動時に未送信Outboxを再送するだけでなく、未完了ジョブも復旧する
5. Cloudから設定やジョブを受け取るHTTPエンドポイントを追加する

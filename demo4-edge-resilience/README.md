# Demo4 Edge Resilience

Edge heavy構成で重要になる、**Cloud送信失敗・再送・未送信データの保持**を確認するためのApache Pekko Typed Actorサンプル。

---

## このデモの目的

Demo3では、Edge内で処理してLocalStore / Outboxに保存するところまでを確認した。

Demo4ではさらに一歩進めて、Cloud同期に失敗してもデータを失わず、後で再送する動きを確認する。

```text
Edgeで処理
  ↓
Outboxに保存
  ↓
Cloud送信を試す
  ↓
失敗したら未送信のまま残す
  ↓
一定時間後に再送
  ↓
成功したらSENTにする
```

---

## 構成

```text
EdgeApp
  ├─ EdgeNode
  │   ├─ JobActor
  │   └─ DeviceActor
  │
  ├─ CloudSyncActor
  │   └─ CloudClient（擬似Cloud）
  │
  └─ LocalStore
      ├─ jobs.tsv
      └─ outbox.tsv
```

---

## 重要な前提

このデモもCloudプロセスは起動しない。

CloudClientは、Cloud送信の成功・失敗を再現するための擬似クラス。

つまり、確認しているのは以下。

```text
Cloudそのものとの通信ではなく、
Cloud送信に失敗した場合のEdge側のふるまい
```

---

## 必要なもの

- Java 17以上（OpenJDK系を推奨：Eclipse Temurin / Amazon Corretto など）
- Maven 3.9以上
- Mavenがない場合はDocker Desktop

---

## 実行

### Mavenで実行

```bash
cd demo4-edge-resilience
mvn clean compile exec:java
```

### Dockerで実行

```bash
docker run --rm -v ${PWD}:/app -w /app maven:3.9-eclipse-temurin-17 mvn clean compile exec:java
```

---

## 成功判定

実行後、以下のファイルを見る。

```text
edge-data/vehicle-001/jobs.tsv
edge-data/vehicle-001/outbox.tsv
```

### jobs.tsv

ジョブ状態の履歴。

```text
QUEUED
RUNNING
COMPLETED
```

が出ていれば、Edge側でジョブ処理できている。

### outbox.tsv

Cloudへ送る予定の結果。

Demo4では以下のような列を持つ。

```text
status createdAt jobId deviceId attempts nextRetryAt lastError resultText
```

見るべきは先頭の `status`。

```text
UNSENT → まだ送れていない
SENT   → Cloud送信成功扱い
```

---

## 標準実行で起きること

標準では、Cloud送信が各ジョブごとに最初の2回だけ失敗する。

```text
CLOUD_FAILS_BEFORE_SUCCESS=2
```

そのためログには以下のような流れが出る。

```text
Cloud同期失敗
Cloud同期失敗
Cloud同期成功
```

最終的に `outbox.tsv` のstatusが `SENT` になれば成功。

---

## Cloudが完全にオフラインのケース

Cloudがずっと使えない状態を試す。

### PowerShell

```powershell
docker run --rm -v ${PWD}:/app -w /app `
  -e CLOUD_ONLINE=false `
  maven:3.9-eclipse-temurin-17 `
  mvn clean compile exec:java
```

この場合、`outbox.tsv` は `UNSENT` のまま残る。

これは失敗ではなく、**Cloudに送れない結果をEdge側で保持できている** という確認。

---

## Cloud復帰を試す

一度Cloudオフラインで実行したあと、次にCloudオンラインで再実行する。

このとき、同じジョブを再投入しないように `SUBMIT_DEMO_JOBS=false` を指定する。

### PowerShell

```powershell
docker run --rm -v ${PWD}:/app -w /app `
  -e SUBMIT_DEMO_JOBS=false `
  -e CLOUD_ONLINE=true `
  -e CLOUD_FAILS_BEFORE_SUCCESS=0 `
  maven:3.9-eclipse-temurin-17 `
  mvn clean compile exec:java
```

これで、前回 `UNSENT` として残っていたOutboxが `SENT` になる。

---

## このデモで確認できるレジリエンス

```text
できていること
- Cloud送信に失敗しても結果を消さない
- 未送信データをOutboxに残す
- 一定時間後に再送する
- 成功したらSENTにする
- 再起動後もOutboxを読み直して送信できる
```

---

## まだ本格実装ではないこと

```text
まだ弱いこと
- 本物のCloud API通信ではない
- OutboxはTSVファイルで簡易実装
- 同時実行制御は簡易
- idempotency keyによる重複送信対策は未実装
- RUNNING中にプロセスが落ちたジョブの復旧は未実装
- DeviceActor失敗時のSupervisor戦略は未実装
```

---

## Demo3との違い

```text
Demo3:
  Edgeで処理してOutboxに保存する

Demo4:
  Outboxに保存したあと、失敗しても消さずに再送する
```

---

## 一言でいうと

```text
Demo3 = Edge側に保存できる
Demo4 = 保存した結果を失敗しても再送できる
```

# Pekko Edge Remote Demo

Cloud heavy から Edge heavy へ寄せるための、Apache Pekko Typed Actor サンプルです。

この版では、前回の単一JVM版から一歩進めて、**Cloud と EdgeNode を別Javaプロセス**として起動します。

## 何が変わったか

前回：

```text
1つのJavaプロセス
  ├─ Cloud Actor
  ├─ EdgeNode Actor
  └─ DeviceActor
```

今回：

```text
Edge用Javaプロセス
  └─ EdgeNode Actor
      └─ DeviceActor

Cloud用Javaプロセス
  └─ Cloud Actor

Cloud Actor → Pekko Remote → EdgeNode Actor
```

つまり、Cloud と Edge は同じJVM内ではなく、**別々に起動したプロセス同士**でメッセージ通信します。

## 必要なもの

- Docker Desktop
- もしくは Java 17以上 + Maven 3.9以上

## ファイル構成

```text
src/main/java/com/example/demo/
├─ EdgeApp.java        # Edge側プロセスの起動クラス
├─ CloudApp.java       # Cloud側プロセスの起動クラス
├─ EdgeNode.java       # Edge側Actor
├─ Cloud.java          # Cloud側Actor
├─ DeviceActor.java    # デバイス処理Actor
├─ Protocol.java       # Actor間で送るメッセージ定義
├─ AppConfig.java      # Pekko Remote設定
└─ CborSerializable.java
```

## 実行方法

### Dockerで実行する場合

Maven をローカルに入れていない場合は、Dockerで実行する。

最初に Docker ネットワークを1回だけ作ります。

```powershell
docker network create pekko-demo-net
```

ターミナルを2つ開いて、まず Edge 側を起動します。

```powershell
docker run --rm --name edge-node `
  --network pekko-demo-net `
  -e PEKKO_HOST=edge-node `
  -e PEKKO_BIND_HOST=0.0.0.0 `
  -v ${PWD}:/app -w /app `
  maven:3.9-eclipse-temurin-17 `
  mvn compile exec:java "-Dexec.mainClass=com.example.demo.EdgeApp"
```

Edge 側は起動したままにしてください。

起動すると、`target/edge-ref.txt` に EdgeNode Actor の参照文字列が出力されます。

次に別ターミナルで Cloud 側を起動します。

```powershell
docker run --rm --name cloud-node `
  --network pekko-demo-net `
  -e PEKKO_HOST=cloud-node `
  -e PEKKO_BIND_HOST=0.0.0.0 `
  -v ${PWD}:/app -w /app `
  maven:3.9-eclipse-temurin-17 `
  mvn compile exec:java "-Dexec.mainClass=com.example.demo.CloudApp"
```

CloudApp は `target/edge-ref.txt` を読み取り、EdgeNode にジョブを送ります。

### Java / Maven をローカルに入れている場合

ターミナルを2つ開きます。

#### 1. Edge側を起動

```bash
mvn compile exec:java -Dexec.mainClass=com.example.demo.EdgeApp
```

#### 2. Cloud側を起動

```bash
mvn compile exec:java -Dexec.mainClass=com.example.demo.CloudApp
```

## 実行時の流れ

```text
CloudApp 起動
  ↓
Cloud Actor が EdgeNode ActorRef を読み込む
  ↓
Cloud Actor が EdgeNode に ProcessJob を送信
  ↓
EdgeNode が DeviceActor に RunTask を送信
  ↓
DeviceActor が処理
  ↓
DeviceActor → EdgeNode → Cloud Actor に結果返却
```

## 見るポイント

- `CloudApp` と `EdgeApp` は別Javaプロセス
- Cloud は実処理を持たず、Edge に命令を送るだけ
- Edge は Cloud からのジョブを受け、DeviceActor に処理を振る
- Cloud には結果だけ返る
- `Protocol.java` に Actor 間のメッセージを集約している
- `AppConfig.java` で Pekko Remote のポートを分けている

## 使用ポート

```text
EdgeSystem  : 127.0.0.1:25520
CloudSystem : 127.0.0.1:25521
```

## Dockerでのポイント

- `PEKKO_HOST` は他プロセスから到達されるホスト名です
- `PEKKO_BIND_HOST=0.0.0.0` にすると、コンテナ内ですべてのNICで待ち受けます
- `edge-node` と `cloud-node` は Docker ネットワーク上の名前として使っています
- `target/edge-ref.txt` は共有マウントされたプロジェクトフォルダ内に出力されるため、Cloud 側コンテナからも読めます

## 前回との違い

前回は、同じプロセス内でActorを分けていただけです。

```text
Cloud Actor → EdgeNode Actor
```

今回からは、Actor同士のメッセージがプロセス境界を越えます。

```text
Cloud Java Process → Pekko Remote → Edge Java Process
```

これで「分散処理のミニチュア」から、少しだけ実際の分散処理に近づきます。

## 次に拡張するなら

1. CloudからEdgeへの指令をHTTP API経由にする
2. EdgeNodeにLocalDB/LocalQueueを追加する
3. ジョブ状態をEdge側に永続化する
4. 通信断時の再送処理をCloudSyncActorとして追加する
5. Pekko Cluster / Cluster Shardingを導入する

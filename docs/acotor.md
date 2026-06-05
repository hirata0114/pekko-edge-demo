# 01 Actorモデル

## この章のゴール

この章を読み終えると、次のことを説明できるようになる。

* Actorとは何か
* なぜActorモデルが必要なのか
* スレッドとの違い
* オブジェクト指向との違い
* PekkoでActorがどのように実装されるか
* demo1〜demo4でActorがどこに使われているか

---

# 1. Actorモデルとは

Actorモデルとは、

```text
状態を持ち、
メッセージを受け取り、
1件ずつ処理する独立した単位
```

としてシステムを組み立てる考え方である。

まずは「メソッド呼び出し」ではなく「メッセージ送信」でつながる、という点を押さえると理解しやすい。

## オブジェクト指向との最初の違い

通常のオブジェクト指向では、呼び出し側が相手のメソッドを直接実行する。

```java
service.process();
```

Actorモデルでは、相手に対して「この仕事をお願いします」というメッセージを送る。

```text
+-----------+        RunTask        +-----------+
| Actor A   | -------------------> | Actor B   |
+-----------+                      +-----------+
                                         |
                                         v
                                      処理する
```

## ひとことで言うと

```text
オブジェクト指向:
  相手のメソッドを直接呼ぶ

Actorモデル:
  相手にメッセージを送って処理してもらう
```

---

# 2. なぜActorモデルが必要なのか

複数の処理が同時に動くシステムでは、次のような問題が起きやすい。

```text
状態の競合
同期処理の複雑化
ロックの増加
デッドロック
```

たとえば、複数スレッドが同じ値を同時に更新すると壊れることがある。

```java
counter++;
```

期待値は1000でも、実際にはそうならないことがある。

```text
期待値: 1000
実際  : 987
```

## 何が起きているか

`counter++` は見た目は1行でも、内部ではおおむね次のような流れになる。

```text
1. 値を読む
2. 1足す
3. 値を書き戻す
```

この途中に別スレッドが割り込むと、更新が失われる。

```text
Thread A: counter = 10 を読む
Thread B: counter = 10 を読む
Thread A: 11 を書く
Thread B: 11 を書く

本当は 12 になってほしいが、結果は 11
```

## Actorが助けてくれる点

Actorは基本的に、

```text
1つのActorの中では
メッセージを1件ずつ順番に処理する
```

という形で考えられるため、共有状態への同時書き込みを減らしやすい。

```text
複数スレッドで共有変数を奪い合う
            ↓
Actorごとに状態を閉じ込める
            ↓
メッセージでやり取りする
```

---

# 3. Actorの基本構造

Actorは大きく3つの要素で考えるとわかりやすい。

```text
+----------------------+
|        Actor         |
|----------------------|
| State    : 状態      |
| Behavior : 振る舞い  |
| Mailbox  : 受信箱    |
+----------------------+
```

## 全体の流れ

```text
メッセージ送信
      |
      v
+-------------+
|  Mailbox    |  受信したメッセージをためる
+-------------+
      |
      v
+-------------+
|  Behavior   |  次に何をするか決める
+-------------+
      |
      v
+-------------+
|   State     |  状態を更新する
+-------------+
```

---

## State

StateはActorが内部に持つ状態である。

例:

```text
PENDING
RUNNING
COMPLETED
FAILED
```

たとえばジョブ管理Actorなら、今そのジョブがどこまで進んでいるかをStateとして持てる。

```text
RunJob受信前   : PENDING
RunJob受信後   : RUNNING
処理完了後     : COMPLETED
```

---

## Behavior

Behaviorは、メッセージを受け取ったときにどう振る舞うかを表す。

```text
受け取ったメッセージごとに
何をするかを定義する
```

例:

```text
RunJob
  ↓
状態を RUNNING にする

CompleteJob
  ↓
状態を COMPLETED にする
```

図にすると次のようになる。

```text
          +------------------+
RunJob -> | start processing | -> RUNNING
StopJob ->| stop processing  | -> STOPPED
Retry   ->| retry            | -> RUNNING
          +------------------+
```

---

## Mailbox

MailboxはActor専用の受信キューである。

```text
+---------+     +-----------+     +-----------+
| Message | --> | Mailbox   | --> | Actor     |
+---------+     +-----------+     +-----------+
```

メッセージはまずMailboxに入り、Actorはそこから1件ずつ取り出して処理する。

```text
Mailbox
├ RunJob
├ RetryJob
└ CancelJob
```

この「いったん並べる」仕組みが、Actorモデルの理解でかなり重要である。

---

# 4. Actorは小さな独立ワーカー

Actorはイメージとして、

```text
超軽量なサービス
または
自分専用の受信箱を持つ作業者
```

と考えるとわかりやすい。

```text
       依頼を送る
           |
           v
+------------------+
|   JobActor       |
|------------------|
| inbox あり       |
| 状態を持つ       |
| 自分で判断する   |
+------------------+
```

ポイントは「他の処理から直接中身を書き換えられない」ことにある。

---

# 5. オブジェクトとの違い

## 通常の呼び出し

```text
UserService
   |
   v
OrderService
   |
   v
MailService
```

この形では、呼び出し元は呼び出し先のメソッドを直接使う。

## Actorでの呼び出し

```text
UserActor
   |
   |  CreateOrder
   v
OrderActor
   |
   |  SendMail
   v
MailActor
```

Actorでは「命令を直接実行する」のではなく、「依頼メッセージを送る」。

## 違いを表にすると

| 観点 | 通常のオブジェクト | Actor |
| --- | --- | --- |
| 呼び出し方 | メソッド呼び出し | メッセージ送信 |
| 状態の扱い | 共有しやすい | Actor内部に閉じ込めやすい |
| 並行処理 | 呼び出し側が意識しやすい | 分離しやすい |
| 責務の見え方 | クラス中心 | 振る舞いと責務中心 |

---

# 6. スレッドとの違い

初心者が混同しやすいが、ActorとThreadは別物である。

```text
Actor  = 論理的な処理単位
Thread = 実行資源
```

## 関係を図で見る

```text
            +-------------------+
            |      Thread 1     |
            +-------------------+
              |    |    |    |
              v    v    v    v
           Actor Actor Actor Actor

            +-------------------+
            |      Thread 2     |
            +-------------------+
              |    |    |
              v    v    v
           Actor Actor Actor
```

つまり、

```text
Actor 1つ = Thread 1本
```

ではない。

1本のスレッドの上で、多数のActorが順番に実行されることがある。

## ここが大事

```text
Actorは「役割」
Threadは「CPUで動かすための手段」
```

この違いを分けて理解すると、Pekkoの設計がかなり読みやすくなる。

---

# 7. PekkoでのActor

Pekkoでは、Actorの振る舞いを `Behavior` として定義する。

```java
public class DeviceActor {

    public static Behavior<DeviceCommand> create() {
        return Behaviors.receive(DeviceCommand.class)
            .onMessage(RunTask.class, msg -> {
                System.out.println("実行");
                return Behaviors.same();
            })
            .build();
    }
}
```

## このコードを図にすると

```text
RunTask メッセージ受信
          |
          v
+-----------------------------+
| DeviceActor の Behavior     |
| "実行" を出力する           |
+-----------------------------+
          |
          v
次のメッセージを待つ
```

## 読み方

```text
Behaviors.receive(...)
  受信できるメッセージ型を定義

.onMessage(RunTask.class, ...)
  RunTask を受けたときの処理を定義

Behaviors.same()
  振る舞いは変えず、そのまま継続
```

---

# 8. ActorRef

Actorへアクセスするための参照が `ActorRef` である。

```java
ActorRef<DeviceCommand>
```

Actor同士は相手の中身を直接触らない。

```text
相手のメソッドを直接呼ぶ
  ではなく
ActorRef にメッセージを送る
```

## 図で見る

```text
+-------------+        send(message)       +----------------------+
| CloudActor  | -------------------------> | ActorRef<DeviceCmd>  |
+-------------+                            +----------------------+
                                                      |
                                                      v
                                                +-----------+
                                                | DeviceActor|
                                                +-----------+
```

## ActorRefがある意味

```text
Actorの実体を隠せる
通信方法を統一できる
疎結合にしやすい
```

---

# 9. demo1でのActor

demo1では、次のような流れでActorが分担している。

```text
+------------+     指示      +---------------+     実行      +-------------+
| CloudActor | -----------> | EdgeNodeActor | -----------> | DeviceActor |
+------------+              +---------------+              +-------------+
```

## 役割

### CloudActor

```text
ジョブを指示する
```

### EdgeNodeActor

```text
ジョブを受け取り、
どのDeviceに流すかを管理する
```

### DeviceActor

```text
実際の処理を行う
```

## ひと目で言うと

```text
CloudActor    = 司令塔
EdgeNodeActor = 現場監督
DeviceActor   = 作業担当
```

---

# 10. demo3でのActor

demo3では責務がさらに分かれている。

```text
+----------+
| EdgeNode |
+----------+
     |
     v
+------------+     実行依頼     +-------------+     同期依頼     +----------------+
| JobActor   | ---------------> | DeviceActor | ---------------> | CloudSyncActor |
+------------+                  +-------------+                  +----------------+
```

## 役割

### JobActor

```text
ジョブの状態管理
```

### DeviceActor

```text
デバイス処理の実行
```

### CloudSyncActor

```text
クラウドとの同期
再送制御
```

## なぜ分けるのか

1つのActorに全部入れると、

```text
状態管理
実処理
再送
通信失敗時の扱い
```

が混ざって見通しが悪くなる。

分けることで、

```text
どのActorが何に責任を持つか
```

がはっきりする。

---

# 11. 実務での考え方

Actorは

```text
クラス単位
```

ではなく、

```text
責務単位
```

で切るのが基本である。

## 良い分け方

```text
VehicleActor   : 車両全体の状態
JobActor       : ジョブ管理
CloudSyncActor : クラウド同期
SensorActor    : センサー入力処理
```

## 悪い分け方

```text
EverythingActor
```

## なぜか

責務を分けないと、

```text
状態が肥大化する
メッセージが増えすぎる
変更の影響範囲が広がる
テストしづらくなる
```

## 判断のコツ

次の問いで考えると分割しやすい。

```text
このActorは何の責任を持つか
失敗したとき何に影響するか
どの状態を自分だけで持つべきか
```

---

# 12. 車載Edgeでの利用例

車載Edgeでは、たとえば次のように責務を分けられる。

```text
          +--------------+
          | VehicleActor |
          +--------------+
            |          |
            |          |
            v          v
   +-------------+   +----------------+
   | SensorActor |   | CloudSyncActor |
   +-------------+   +----------------+
        |                  |
        v                  v
   センサー処理         クラウド同期
```

## 例

### VehicleActor

```text
車両ごとの全体状態を持つ
```

### SensorActor

```text
センサー入力を処理する
```

### CloudSyncActor

```text
結果をクラウドへ送る
失敗したら再送する
```

この形にすると、現場の処理とクラウド同期を分離しやすい。

---

# 13. まとめ

Actorとは、

```text
状態を持ち、
メッセージを受け取り、
独立して動作する処理単位
```

である。

特に大事なのは次の3点である。

```text
1. 直接呼び出しではなく、メッセージでやり取りする
2. 状態をActorの中に閉じ込める
3. 責務ごとにActorを分ける
```

Pekkoは、このActorモデルを実装するためのフレームワークである。

最後に図でまとめるとこうなる。

```text
      メッセージ送信
            |
            v
+-------------------+
|       Actor       |
|-------------------|
| State             |
| Behavior          |
| Mailbox           |
+-------------------+
            |
            v
      次のActorへ送る
```

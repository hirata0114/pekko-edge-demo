# 04 Message Driven（メッセージ駆動）

## この章のゴール

この章を読み終えると、次のことを説明できるようになる。

* メッセージ駆動とは何か
* なぜメソッド呼び出しではダメなのか
* Actorモデルとの関係
* Event Drivenとの違い
* KafkaやSQSとの関係
* PekkoがなぜMessage中心なのか
* demo1〜demo4で何が起きていたのか

---

# 1. メッセージ駆動とは

メッセージ駆動とは、

```text
処理を直接呼び出さず
メッセージを送ることで
処理を依頼する設計
```

のことである。

## ひとことで言うと

```text
メソッドを呼ぶ世界
  ではなく
メッセージを送る世界
```

である。

## 図で見る

```text
Client
  |
  | CreateOrder
  v
OrderActor
```

呼び出し側は、

```text
「何をしてほしいか」
```

を伝えるだけでよい。

---

# 2. 普通のプログラム

通常のプログラムでは、相手のメソッドを直接呼び出す。

```java
orderService.create();
```

## 実際に起きていること

```text
呼ぶ
 ↓
相手が実行する
 ↓
終わったら戻る
```

図にするとこうなる。

```text
Caller
  |
  | create()
  v
OrderService
  |
  | 実行
  v
return
```

## 呼び出し側が知っていること

呼び出し側は少なくとも次を知っている。

```text
クラス名
メソッド名
引数
戻り値
```

この時点で、相手の実装に強く依存している。

---

# 3. Message Driven

Message Drivenでは、相手のメソッドを直接呼ばない。

代わりに、

```text
「注文を作成して」
```

という意味のメッセージを送る。

## イメージ

```text
Client
  |
  | CreateOrder
  v
OrderActor
```

## ここで大事なこと

呼び出し側が知る必要があるのは、

```text
CreateOrder というメッセージ
```

だけである。

相手の内部実装は知らなくてよい。

---

# 4. なぜ必要なのか

なぜメッセージ駆動が必要かというと、

```text
呼び出し側と呼ばれる側の結びつきを弱くしたい
```

からである。

通常の呼び出しでは、

```java
service.process();
```

のように、呼び出し側が相手の中身をかなり前提にしている。

## 問題の構図

```text
呼び出し側
   ↓ 強く依存
呼ばれる側
```

この依存が強いと、変更に弱くなる。

---

# 5. 密結合

たとえば、

```java
device.process();
```

と書くと、呼び出し側は次を知る必要がある。

```text
Deviceクラスがあること
process() というメソッド名
必要な引数
戻り値の扱い
```

これを

```text
密結合
```

という。

## 図で見る

```text
Cloud
  |
  | Device.process() を知っている
  v
Device
```

## 密結合だと何が困るか

```text
相手の変更が自分に波及する
置き換えがしづらい
テストしづらい
分散しづらい
```

---

# 6. Message Drivenだと何が違うか

Message Drivenでは、

```text
RunTask
```

というメッセージだけ知っていればよい。

## 図

```text
Cloud
  |
  | RunTask
  v
Edge
```

Cloud側は、

```text
Edge のクラス構造
内部メソッド
内部状態
```

を知らなくてよい。

## つまり

```text
相手の実装ではなく
メッセージ契約だけに依存する
```

ということになる。

---

# 7. 郵便の例

この考え方は郵便にたとえると分かりやすい。

## 通常呼び出し

```text
相手の部屋まで行く
 ↓
直接話す
 ↓
返事をもらう
```

## Message Driven

```text
ポストへ投函する
 ↓
相手が後で読む
 ↓
必要なら返事が来る
```

## 図で見る

```text
通常:
  自分 ----直接訪問----> 相手

Message Driven:
  自分 ----投函----> ポスト ----> 相手
```

ポイントは、

```text
送る側と受ける側の時間が分離される
```

ことにある。

---

# 8. 非同期との関係

前章で学んだ

```text
同期
非同期
```

とも深くつながる。

## 同期

```text
呼ぶ
 ↓
待つ
 ↓
戻る
```

## メッセージ送信

```text
送る
 ↓
基本的にはそこで終わり
 ↓
相手は後で処理する
```

そのため、

```text
Message Driven
=
非同期と相性が良い
```

のである。

## 図で比較

```text
同期:
  Caller
    |
    | method call
    v
  Callee
    |
    v
  return

Message:
  Sender
    |
    | message
    v
  Mailbox
    |
    v
  Receiver
```

---

# 9. Actorモデルとの関係

Actorモデルは本質的に

```text
Message Driven
```

である。

Actorは通常のオブジェクトのように、

```text
相手のメソッドを直接呼ばない
```

代わりに、

```java
device.tell(...)
```

のようにメッセージを送る。

## つまり

```text
Actor同士の会話は
メッセージ送信だけで成り立つ
```

ということである。

---

# 10. demo1を振り返る

demo1 の見た目は次のようである。

```text
CloudActor
 ↓
EdgeNodeActor
 ↓
DeviceActor
```

しかし実際には、すべて直接呼び出しではなくメッセージでつながっている。

## 実際のイメージ

```text
CloudActor
   |
   | tell(RunTask)
   v
EdgeNodeActor
   |
   | tell(RunDeviceTask)
   v
DeviceActor
```

## 重要な見方

```text
全部メッセージ
```

でつながっているからこそ、役割分担しやすい。

---

# 11. demo3を振り返る

demo3 では責務がさらに細かく分かれていた。

```text
EdgeNode
 ↓
JobActor
 ↓
DeviceActor
 ↓
CloudSyncActor
```

これも実際には、

```text
全部 Message
```

でつながっている。

## 図で見る

```text
EdgeNode
  |
  | SubmitJob
  v
JobActor
  |
  | RunTask
  v
DeviceActor
  |
  | SyncResult
  v
CloudSyncActor
```

この構成では、

```text
状態管理
実処理
同期
```

をそれぞれ別Actorに任せられる。

---

# 12. なぜ便利なのか

Message Drivenが便利なのは、

```text
相手の中身を変えても
外側への影響を減らしやすい
```

からである。

たとえば `DeviceActor` の内部実装を変えても、

Cloud側は

```text
変更不要
```

なことが多い。

## なぜか

```text
RunTask
```

というメッセージ契約が変わらないからである。

## 図で見る

```text
CloudActor
  |
  | RunTask
  v
DeviceActor v1

後で内部変更

CloudActor
  |
  | RunTask
  v
DeviceActor v2
```

送る側は同じ `RunTask` を送り続けられる。

---

# 13. Message Contract

ここが実務では非常に重要である。

Actor同士は、

```text
メッセージ
```

で契約する。

## 例

```java
RunTask
JobCompleted
SyncResult
```

## これをどう見るか

```text
メソッド一覧
```

ではなく、

```text
システムの会話ルール
```

として見る。

## 図で見る

```text
CloudActor
  |
  | SubmitJob
  v
JobActor
  |
  | RunTask
  v
DeviceActor
  |
  | JobCompleted
  v
JobActor
  |
  | SyncResult
  v
CloudSyncActor
```

この会話の型をきれいに設計することが重要である。

---

# 14. Protocol.java

demoで作った

```text
Protocol.java
```

は、このメッセージ契約をまとめる場所である。

そこには、

```java
SubmitJob
RunTask
JobCompleted
```

などが定義されている。

## つまり

```text
システムの会話集
```

である。

## 図にすると

```text
Protocol.java
├ SubmitJob
├ RunTask
├ JobCompleted
└ SyncResult
```

これを見ると、

```text
このシステムで何が飛び交うか
```

が分かる。

---

# 15. なぜProtocolを分けるのか

メッセージが各クラスに散らばると、全体像が見えにくい。

## 悪い例

```java
Cloud.java
Device.java
Job.java
```

の中にメッセージ定義が散乱する。

## 良い例

```text
Protocol.java
```

へ集約する。

## 比較

```text
散らばる:
  どこに何のメッセージがあるか分からない

集約する:
  会話ルールを一箇所で読める
```

レビューや保守でもかなり効く。

---

# 16. メッセージの設計

Message Drivenでは、

```text
メッセージそのものの設計
```

が重要である。

## 良いメッセージ

```java
RunTask(
  jobId,
  deviceId,
  payload
)
```

## 悪いメッセージ

```java
Object data
```

## なぜ悪いか

```text
何を意味するのか分からない
必要な項目が見えない
型安全でない
受信側の責務があいまいになる
```

## 良いメッセージの条件

```text
意味が名前で分かる
必要な情報が明確
受信側が次の行動を決められる
余計な情報を持ちすぎない
```

---

# 17. Eventとの違い

ここはよく混同される。

## Message

```text
やってください
```

## Event

```text
やりました
```

## 例

Message:

```text
RunTask
```

Event:

```text
TaskCompleted
```

## 図で見る

```text
Message:
  Sender
    |
    | RunTask
    v
  Receiver

Event:
  Producer
    |
    | TaskCompleted
    v
  Listener
```

## 違いを表にすると

| 観点 | Message | Event |
| --- | --- | --- |
| 意味 | 依頼 | 発生通知 |
| 例 | `RunTask` | `TaskCompleted` |
| ニュアンス | これをしてほしい | これが起きた |
| 受信側 | 実行責務を持つことが多い | 反応するだけのことも多い |

---

# 18. Kafkaとの関係

Kafkaも広い意味では

```text
Message Driven
```

の仲間として理解できる。

## 基本構図

```text
Producer
  ↓
Topic
  ↓
Consumer
```

## 図

```text
Producer
  |
  | message
  v
Topic
  |
  | message
  v
Consumer
```

Actorとまったく同じではないが、

```text
送信側と受信側を分離する
```

という考え方が似ている。

---

# 19. SQSとの関係

Amazon SQS も同じく Message Driven の例である。

## 基本構図

```text
送信
 ↓
Queue
 ↓
受信
```

## 図

```text
Sender
  |
  | message
  v
Queue
  |
  | poll / receive
  v
Receiver
```

これも、

```text
相手を直接呼ばず
間にメッセージを置く
```

設計である。

---

# 20. 車載Edgeの例

車載Edgeでも、実際には多くのやり取りをメッセージとして考えられる。

```text
CameraActor
 ↓
ImageCaptured

AnalyzerActor
 ↓
ImageAnalyzed

CloudSyncActor
 ↓
SyncRequested
```

## 図で見る

```text
CameraActor    -- ImageCaptured --> AnalyzerActor
AnalyzerActor  -- ImageAnalyzed --> CloudSyncActor
CloudSyncActor -- SyncRequested --> Cloud
```

全部メッセージでつながるので、

```text
取得
解析
同期
```

を疎結合に分離できる。

---

# 21. Message Drivenの利点

## 疎結合

```text
相手の実装を知らなくてよい
```

## 非同期

```text
待たずに進みやすい
```

## 拡張しやすい

```text
ActorやConsumerを追加しやすい
```

## 分散しやすい

```text
別JVM
別プロセス
別サーバ
```

でも考え方を保ちやすい。

## まとめ図

```text
Message Driven
   ├ 疎結合
   ├ 非同期
   ├ 拡張性
   └ 分散しやすさ
```

---

# 22. Message Drivenの欠点

便利だが、難しさもある。

## デバッグが難しい

同期処理なら、

```text
上から順に追える
```

ことが多い。

しかしメッセージ駆動では、

```text
誰が送ったか
どこへ届いたか
いつ処理されたか
```

を追う必要がある。

## 図で違いを見る

```text
同期:
  main -> serviceA -> serviceB -> serviceC

Message:
  actorA -> msg1 -> actorB
  actorB -> msg2 -> actorC
  actorC -> msg3 -> actorD
```

ログ設計やトレース設計が重要になる。

---

# 23. Pekkoの本質

初心者の見え方では、

```text
Pekko = Actorライブラリ
```

に見える。

しかし一段理解が進むと、

```text
Pekko = Message Driven Framework
```

と捉えたほうが本質に近い。

## なぜか

Pekkoで設計しているのは、

```text
クラス階層
```

よりも、

```text
誰が
どのメッセージを受け取り
どの状態へ進み
次に誰へ何を送るか
```

だからである。

---

# 24. あなたの案件との関係

あなたの案件でも、Cloud主導でもEdge主導でも、実態は Message Driven として見られる。

## Cloud heavy

```text
Cloud
 ↓
命令メッセージ
 ↓
Edge
```

## Edge heavy

```text
Edge
 ↓
状態管理
 ↓
Message
 ↓
処理
```

どちらも本質は、

```text
メッセージを中心に責務を分ける
```

設計である。

## つまり

```text
DBの状態
Actorの状態
Cloudとのやり取り
```

をすべてメッセージの流れとして捉えると整理しやすい。

---

# 25. まとめ

Message Drivenとは、

```text
メソッドを呼ぶのではなく
メッセージを送る設計
```

である。

Actorモデルは、

```text
Message Driven
```

の代表例である。

Pekkoでは、

```text
Actor
 ↓
Message
 ↓
Mailbox
 ↓
Actor
```

の流れでシステムが動いている。

特に大事なのは次の3点である。

```text
1. 実装ではなくメッセージ契約でつなぐ
2. メッセージは非同期処理と相性が良い
3. Protocol設計がシステム全体の読みやすさを決める
```

そのため、

```text
Actor
 ↓
状態遷移
 ↓
非同期
 ↓
Message Driven
```

は1つの流れとして理解する必要がある。

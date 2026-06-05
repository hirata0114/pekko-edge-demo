# 03 Async（非同期）

## この章のゴール

この章を読み終えると、次のことを説明できるようになる。

* 同期処理と非同期処理の違い
* なぜ非同期が必要なのか
* JavaScriptで学んだイベントループとの関係
* Javaの `Future` / `CompletableFuture` とは何か
* Pekkoと非同期の関係
* Actorモデルがなぜスケールするのか

---

# 1. 非同期とは

非同期を理解するには、まず同期処理から見ると分かりやすい。

## 同期処理

同期処理とは、

```text
前の処理が終わるまで待って
次へ進む処理
```

のことである。

図にするとこうなる。

```text
処理A
 ↓ 完了待ち
処理B
 ↓ 完了待ち
処理C
```

## 例

```java
save();
send();
notifyUser();
```

実行イメージ:

```text
save が終わる
   ↓
send が始まる
   ↓
send が終わる
   ↓
notifyUser が始まる
```

## ひとことで言うと

```text
同期 = 呼んだら、終わるまで待つ
```

---

# 2. 非同期処理

非同期処理とは、

```text
処理を開始したら
完了を待たずに
次へ進む処理
```

のことである。

## 図で見る

```text
処理開始
   |
   v
依頼だけしてすぐ戻る
   |
   v
次の処理へ進む

その裏側で:
別の処理が進む
```

## 例

```java
sendAsync();
```

イメージ:

```text
Main処理:
  送信開始
    ↓
  すぐ戻る
    ↓
  次の仕事を続ける

裏側:
  送信中...
  完了...
```

## ひとことで言うと

```text
非同期 = 依頼して、待たずに先へ進む
```

---

# 3. 同期と非同期の違い

最初にここをはっきり分けておくと、その後が理解しやすい。

## 同期

```text
呼ぶ
 ↓
待つ
 ↓
戻る
```

## 非同期

```text
依頼する
 ↓
すぐ戻る
 ↓
後で完了する
```

## 横に並べてみる

```text
同期:                     非同期:

Main                      Main
 |                         |
 |--処理開始-->            |--処理開始-->
 |   待つ                  |   すぐ戻る
 |   待つ                  |--次の処理-->
 |   待つ                  |
 |<--結果が返る--          |   (裏で処理継続)
```

---

# 4. なぜ非同期が必要か

非同期が必要な理由は、

```text
遅い処理を待っている間に
他の仕事を止めないため
```

である。

たとえばCloud送信を考える。

## 同期の場合

```text
Cloudへ送信
   ↓
応答待ち 5秒
   ↓
その間、他の処理が止まる
```

図:

```text
Main Thread
   |
   | sendToCloud()
   |
   |---- 5秒待機 ----|
   |
   v
次の処理
```

## 非同期の場合

```text
Cloud送信開始
   ↓
待たずに戻る
   ↓
他の処理を続行できる
```

図:

```text
Main Thread                  Cloud送信処理
   |                              |
   | sendAsync()                  |
   |----------------------------->|
   | すぐ戻る                      |
   v                              |
次の処理                          | 送信中...
                                  | 応答受信
                                  v
                               完了
```

---

# 5. レストランで例える

非同期は、レストランの例で考えると分かりやすい。

## 同期

```text
注文
 ↓
料理ができるまでその場で待つ
 ↓
受け取る
 ↓
会計
```

これは、

```text
その場を離れられない
```

状態である。

## 非同期

```text
注文
 ↓
呼び出しベルを受け取る
 ↓
席で待つ
 ↓
完成通知
 ↓
受け取る
```

図で見る:

```text
客                         店
 |                          |
 |---注文-----------------> |
 | <---ベル受取------------ |
 |                          |
 |---席で待つ-------------- |
 |                          | 料理を作る
 | <---完成通知------------ |
 |---受け取る-------------> |
```

ポイントは、

```text
依頼した側が待ち時間を有効活用できる
```

ことである。

---

# 6. JavaScriptで学んだ内容

あなたが学習した

```javascript
setTimeout()
Promise
async/await
```

も、すべて非同期に関係している。

## 例

```javascript
console.log("A");

setTimeout(() => {
  console.log("B");
}, 0);

console.log("C");
```

結果はこうなる。

```text
A
C
B
```

## なぜこうなるか

`setTimeout(..., 0)` は、

```text
今すぐその場で実行
```

ではない。

実際は、

```text
あとで実行する処理として登録する
```

動きになる。

## 流れ

```text
1. "A" を出力
2. setTimeout のコールバックを登録
3. "C" を出力
4. call stack が空いたあとで "B" を実行
```

---

# 7. JavaScriptのイベントループ

JavaScriptは基本的に

```text
シングルスレッド
```

で動く。

そのため、

```text
あとでやる処理
```

をキューに積んで順番に処理する。

## 基本イメージ

```text
Call Stack
   |
   | 空いたら取り出す
   v
Event Loop
   |
   | 次の処理を渡す
   v
Task Queue
```

## もう少し具体的に

```text
1. 実行中の処理は Call Stack に乗る
2. setTimeout のコールバックは Task Queue に入る
3. Call Stack が空いたら Event Loop が Queue から取り出す
4. コールバックが実行される
```

## 図で流れを見る

```text
console.log("A")   -> すぐ実行
setTimeout(...)    -> コールバックを登録
console.log("C")   -> すぐ実行
Call Stack が空く  -> "B" を実行
```

つまりJavaScriptでは、

```text
1本のスレッドの中で
実行タイミングをずらすことで非同期を実現している
```

---

# 8. Javaの非同期

JavaはJavaScriptと少し違う。

Javaは

```text
マルチスレッド
```

を使える。

そのため非同期処理は、

```text
別スレッドへ仕事を渡す
```

という形で実装されることが多い。

## 例

```java
CompletableFuture.runAsync(() -> {
    sendToCloud();
});
```

## イメージ

```text
Main Thread
   |
   | 非同期実行を依頼
   v
Worker Thread
   |
   | sendToCloud()
   v
処理実行
```

## Main側はどうなるか

```text
Main Thread
   |
   | runAsync(...) を呼ぶ
   |
   | すぐ戻る
   v
次の処理を継続
```

つまりJavaでは、

```text
別スレッドに任せることで
待ち時間を隠す
```

ことができる。

---

# 9. Future

`Future` とは、

```text
未来の結果
```

を表すものだと考えると分かりやすい。

## 例

```java
Future<Result>
```

意味は、

```text
今はまだ結果がない
でも後で Result を受け取れる
```

である。

## 図で見る

```text
今:
  Future<Result>
    |
    +-- 結果はまだ未完成

後で:
  Result が入る
```

## 注意点

`Future` は便利だが、

```text
結果を取りに行くと待つことがある
```

たとえば `get()` を呼ぶと、その場でブロックすることがある。

```text
Future を持っていること自体は非同期
get() で待ち始めると同期的になる
```

---

# 10. CompletableFuture

`CompletableFuture` は `Future` の進化版である。

## 例

```java
CompletableFuture
    .supplyAsync(...)
    .thenApply(...)
    .thenAccept(...);
```

## 何がうれしいか

```text
非同期処理をつなげられる
完了後の処理を書きやすい
コールバックの流れを表現しやすい
```

## イメージ図

```text
処理Aを非同期開始
      |
      v
結果を処理Bへ渡す
      |
      v
最後に処理Cで消費する
```

より図っぽく書くとこうなる。

```text
AsyncA
  |
  v
StepB
  |
  v
StepC
```

## 普通の `Future` との違い

```text
Future:
  結果を後で受け取れる

CompletableFuture:
  結果を後で受け取れる
  さらに、その後の処理もつなげられる
```

---

# 11. Pekkoと非同期

実はActorモデルの本質の1つは

```text
非同期メッセージ処理
```

である。

Actorは通常のメソッド呼び出しのように、

```text
呼んで終わるまで待つ
```

という形を取らない。

代わりに、

```text
メッセージを送る
```

という形を取る。

---

# 12. 通常の呼び出し

通常のメソッド呼び出しは同期で考えやすい。

```java
device.process();
```

流れ:

```text
呼ぶ
 ↓
相手が処理する
 ↓
終わるまで待つ
 ↓
戻る
```

図で見る:

```text
Caller
  |
  | process()
  v
Device
  |
  | 処理する
  v
return
```

これは同期である。

---

# 13. Actorの呼び出し

Actorでは、通常 `tell()` でメッセージを送る。

```java
device.tell(message);
```

流れ:

```text
送る
 ↓
すぐ戻る
 ↓
相手は後で処理する
```

図で見る:

```text
Caller
  |
  | tell(message)
  v
DeviceActor の Mailbox

Caller はすぐ戻る
  |
  v
次の処理

あとで:
  Mailbox から DeviceActor が処理する
```

ここがActorモデルの重要な差である。

```text
メソッド呼び出しではなく
非同期な依頼でつながる
```

---

# 14. Mailbox

Actorが非同期で動ける理由の中心にあるのが `Mailbox` である。

## 図

```text
Message
   |
   v
Mailbox
   |
   v
Actor
```

送ったメッセージはすぐにActor本体を呼ぶのではなく、まずMailboxに入る。

## 何がうれしいか

```text
送信側は待たなくてよい
受信側は順番に処理できる
バースト的な入力を吸収しやすい
```

## イメージ

```text
CloudActor から送れる
EdgeActor から送れる
JobActor から送れる
        |
        v
      Mailbox
        |
        v
    DeviceActor
```

複数の送信元があっても、まずMailboxに集めてから処理できる。

---

# 15. demo1で何が起きているか

demo1 の見た目は次の流れである。

```text
CloudActor
 ↓
EdgeNodeActor
 ↓
DeviceActor
```

しかし実際には、それぞれが同期呼び出ししているわけではない。

## 実際のイメージ

```text
CloudActor
   |
   | tell()
   v
EdgeNodeActor の Mailbox
   |
   v
EdgeNodeActor
   |
   | tell()
   v
DeviceActor の Mailbox
   |
   v
DeviceActor
```

つまり、

```text
全部メッセージでつながっている
```

のであり、基本は非同期である。

---

# 16. demo3で何が起きているか

demo3 ではさらに責務が分かれている。

```text
EdgeNode
 ↓
JobActor
 ↓
DeviceActor
 ↓
CloudSyncActor
```

これも内部的には、

```text
JobActor      へ message
DeviceActor   へ message
CloudSyncActor へ message
```

という連鎖になっている。

## 図で見る

```text
EdgeNode
  |
  | msg
  v
JobActor
  |
  | msg
  v
DeviceActor
  |
  | msg
  v
CloudSyncActor
```

そのため、

```text
Cloud送信待ちで全体が止まりにくい
```

という性質を持つ。

---

# 17. なぜActorはスケールするのか

Actorがスケールしやすい理由の1つは、

```text
待ち時間を減らしやすい
```

ことである。

## 同期的な世界

```text
Aが終わるまで待つ
 ↓
Bが終わるまで待つ
 ↓
Cが終わるまで待つ
```

## Actor的な世界

```text
Aへ送る
Bへ送る
Cへ送る
```

送信した側は待たずに次へ進める。

## 図で比較

```text
同期:
  Main -> A完了待ち -> B完了待ち -> C完了待ち

Actor:
  Main -> Aへ送信
      -> Bへ送信
      -> Cへ送信
```

もちろん受信側では処理時間がかかるが、

```text
呼び出し元が待ちで詰まりにくい
```

というのが大きい。

---

# 18. 非同期の注意点

非同期は便利だが、同期より難しい。

## 同期コード

```text
上から読める
順番が見えやすい
```

## 非同期コード

```text
いつ実行されるかが分かりにくい
どの順で完了するかも注意が必要
```

たとえば、

```text
送信した順番
=
完了する順番
```

とは限らない。

## だから重要になるもの

```text
状態管理
タイムアウト
失敗時の扱い
再試行
```

---

# 19. 状態遷移との関係

前章で学んだ

```text
PENDING
RUNNING
COMPLETED
FAILED
```

が重要になるのは、非同期だからである。

非同期だと、

```text
今どこまで進んだか
```

を見失いやすい。

## 図で見る

```text
StartJob
   |
   v
PENDING -> RUNNING -> COMPLETED
                 \
                  \-> FAILED
```

もし状態がなければ、

```text
今は実行中か？
もう完了したか？
失敗したか？
再送待ちか？
```

が分からない。

だから、

```text
非同期
  ↓
進行状況が見えにくい
  ↓
状態遷移が必要
```

となる。

---

# 20. レジリエンスとの関係

demo4 で扱っている

```text
送信失敗
 ↓
Outbox保存
 ↓
再送
```

も非同期処理の一種である。

## 図で見る

```text
CloudSyncActor
   |
   | 送信
   v
Cloud
   |
   | 失敗
   v
Outboxへ保存
   |
   | 後で再送
   v
再試行
```

もしこれを同期で考えると、

```text
Cloud応答待ちで止まり続ける
```

ことになる。

非同期なら、

```text
今は送れない
  ↓
いったん保存して先に進む
  ↓
後で再送する
```

という設計ができる。

---

# 21. 実務での考え方

非同期システムでは、

```text
処理そのものをその場で完了させる
```

よりも、

```text
処理を開始できる状態にする
```

ことが大事になる。

## Actorでの考え方

```text
Actorへ依頼する
   ↓
すぐ戻る
   ↓
結果は後で返る
```

つまり実務では、

```text
今この場で終わるか
```

ではなく、

```text
依頼を受け付けたか
状態を記録したか
後続が追えるか
```

を重視する。

---

# 22. 車載Edgeでの例

車載Edgeでは複数の処理が同時進行しやすい。

```text
カメラ画像取得
 ↓
画像解析Actor

LiDAR取得
 ↓
LiDARActor

Cloud同期
 ↓
CloudSyncActor
```

## 図で見る

```text
カメラ -----> ImageActor ----\
                              \
LiDAR ------> LiDARActor ------+--> 並行して進む
                              /
Cloud同期 --> CloudSyncActor -/
```

このように、

```text
別々の責務を
別々のActorへ分けて
同時に進める
```

のがActorモデルの強みである。

---

# 23. まとめ

同期は、

```text
呼ぶ
 ↓
待つ
 ↓
戻る
```

非同期は、

```text
依頼する
 ↓
すぐ戻る
 ↓
後で結果が出る
```

という違いを持つ。

PekkoのActorは

```text
非同期メッセージ処理
```

を前提に設計されている。

そのため、次の3つはセットで理解するとよい。

```text
Actorモデル
↓
状態遷移
↓
非同期
```

最後に1枚でまとめるとこうなる。

```text
依頼する
   ↓
Mailboxに入る
   ↓
Actorが後で処理する
   ↓
状態が変わる
   ↓
必要なら次のActorへメッセージを送る
```

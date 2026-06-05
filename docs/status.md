# 02 State Machine（状態遷移）

## この章のゴール

この章を読み終えると、次のことを説明できるようになる。

* 状態遷移とは何か
* なぜ状態遷移が必要なのか
* 状態管理の失敗例
* Pekkoと状態遷移の関係
* JobActorが何をしているか
* 実務でどう設計するか

---

# 1. 状態遷移とは

状態遷移とは、

```text
現在の状態
   +
イベント
   ↓
次の状態
```

のことである。

## まずは最小の例

```text
PENDING
   |
   | Start
   v
RUNNING
   |
   | Success
   v
COMPLETED
```

この図は、

```text
まだ始まっていない
  ↓ Start
実行中になる
  ↓ Success
完了になる
```

という意味である。

## 大事な見方

```text
状態   = 今どんな段階にいるか
イベント = 何が起きたか
遷移   = その結果どう変わるか
```

---

# 2. なぜ状態遷移が必要なのか

システムでは常に、

```text
今どこまで進んだか
```

を管理する必要がある。

たとえばファイルアップロードなら、処理は1回で終わるのではなく段階を持つ。

```text
未開始
  ↓
アップロード中
  ↓
変換中
  ↓
完了

または

失敗
```

## 図で見る

```text
未開始
  |
  v
アップロード中
  |
  v
変換中
  |
  +--> 完了
  |
  +--> 失敗
```

## 状態がないと困ること

状態を持たないと、

```text
今何してるの？
どこまで終わったの？
失敗したのはどこ？
再開できるの？
```

が分からなくなる。

つまり状態遷移は、

```text
システムの現在地を見失わないための地図
```

である。

---

# 3. 状態遷移図

状態遷移は図にすると理解しやすい。

```text
             Start
PENDING --------------> RUNNING
                           |
                           | Success
                           v
                      COMPLETED

RUNNING
   |
   | Failure
   v
 FAILED
```

## 読み方

```text
PENDING で Start が起きたら RUNNING へ進む
RUNNING で Success が起きたら COMPLETED へ進む
RUNNING で Failure が起きたら FAILED へ進む
```

## 1本の矢印の意味

```text
状態A --イベント--> 状態B
```

この形を見たら、

```text
「このイベントが発生したら、次はこの状態になる」
```

と読めばよい。

---

# 4. 状態遷移のルール

重要なのは、

```text
どこから
どこへ
遷移してよいか
```

を先に決めることである。

## OKな遷移

```text
PENDING
   ↓ Start
RUNNING
```

## NGな遷移

```text
COMPLETED
   ↓ Start
RUNNING
```

一度完了したものを、何のルールもなく実行中へ戻してはいけない。

## ルールを決めないと起きること

```text
完了済みなのに再実行される
失敗なのに完了扱いされる
二重送信が起きる
再送制御が壊れる
```

## つまり

状態管理とは単に値を持つことではなく、

```text
許可された遷移だけを通すこと
```

でもある。

---

# 5. 実務でよくある失敗

よくある失敗は、状態を文字列だけで管理することである。

```java
String status;
```

これだと次のような表記ゆれが起きる。

```text
RUNNING
RUNNIG
running
Running
```

## 何が危ないか

```text
比較ミスが起きる
条件分岐が壊れる
入力ミスに気づけない
集計や監視が不正確になる
```

## 推奨

```java
enum JobStatus {
  PENDING,
  RUNNING,
  COMPLETED,
  FAILED
}
```

## イメージ

```text
Stringで管理
  ↓
何でも入ってしまう

enumで管理
  ↓
許可した状態しか入らない
```

---

# 6. 状態遷移表

実務では、遷移ルールを表で整理すると見やすい。

| 現在 | イベント | 次 |
| --- | --- | --- |
| PENDING | Start | RUNNING |
| RUNNING | Success | COMPLETED |
| RUNNING | Failure | FAILED |

## この表の良いところ

```text
実装前にルールを確認できる
漏れたパターンを見つけやすい
レビューしやすい
テストケースにしやすい
```

## 図と表の使い分け

```text
図  : 全体像が直感的にわかる
表  : 実装ルールを厳密に確認しやすい
```

両方あると強い。

---

# 7. Actorと状態遷移

Actorは内部に状態を持てるため、状態遷移と相性が良い。

## 例: JobActor

```text
JobActor
  |
  └ state = PENDING
```

ここに `StartJob` メッセージが届くと、

```text
StartJob 受信
    |
    v
JobActor
  |
  └ state = RUNNING
```

となる。

## 見方

```text
Actorが状態を持つ
        +
メッセージを受ける
        ↓
状態が変わる
```

この形はそのまま状態機械である。

---

# 8. Pekkoでの考え方

PekkoではActorを

```text
状態機械
```

として考えると理解しやすい。

たとえば `Behavior<JobCommand>` は、

```text
JobCommand を受け取って
次にどう振る舞うかを返す仕組み
```

と見られる。

## イメージ図

```text
StartJob
  |
  v
PENDING の Behavior
  |
  v
RUNNING の状態へ

Success
  |
  v
RUNNING の Behavior
  |
  v
COMPLETED の状態へ
```

## つまり

```text
メッセージ受信
   ↓
現在の状態に応じて処理
   ↓
次の状態へ進む
```

これをActorが担っている。

---

# 9. demo3のJobActor

demo3の `JobActor` は、ジョブの状態を管理する役割を持っている。

## 流れ

```text
Cloud
  |
  | SubmitJob
  v
+----------+
| JobActor |
+----------+
```

その後、`JobActor` の内部状態は次のように進む。

```text
PENDING
   |
   | Start
   v
RUNNING
   |
   | Success
   v
COMPLETED
```

## ログの意味

```text
[Job:job-001] RUNNING
[Job:job-001] COMPLETED
```

これらは単なる文字列ではなく、

```text
「JobActor の状態が変わった記録」
```

である。

## 図でまとめる

```text
SubmitJob
   |
   v
JobActor(PENDING)
   |
   | 実行開始
   v
JobActor(RUNNING)
   |
   | 成功通知
   v
JobActor(COMPLETED)
```

---

# 10. 車載Edgeの例

車載Edgeのジョブでも、状態遷移で考えると整理しやすい。

```text
受信
 ↓
解析中
 ↓
保存中
 ↓
同期待ち
 ↓
同期済
```

## 図で見る

```text
受信
  |
  v
解析中
  |
  v
保存中
  |
  v
同期待ち
  |
  v
同期済
```

## 状態管理しないと困ること

```text
どこで止まったか分からない
再実行すべきか分からない
クラウド送信前か送信後か分からない
障害調査が難しくなる
```

---

# 11. レジリエンスとの関係

状態遷移はレジリエンスとも深く関係する。

たとえば `RUNNING` の途中でEdgeが落ちたとする。

```text
PENDING
   ↓
RUNNING   ← ここで障害
```

再起動後も `RUNNING` が残っていれば、

```text
途中で止まった
```

と判断できる。

## 図で見る

```text
処理開始
   |
   v
RUNNING
   |
   | Edge障害
   v
再起動
   |
   v
状態を読む = RUNNING
   |
   v
未完了ジョブとして復旧判断
```

これがレジリエンスの基本である。

## 逆に状態が残っていないと

```text
最初からやり直すべきか分からない
二重実行の危険がある
途中結果を救えない
```

---

# 12. JobActorは何者か

`JobActor` の責務は、

```text
実際の処理を全部やること
```

ではない。

本質は、

```text
ジョブの状態を管理すること
```

である。

## 役割分担

```text
JobActor
  |
  | 実行依頼
  v
DeviceActor

JobActor が持つ状態:
  PENDING / RUNNING / COMPLETED / FAILED
```

## 一言でいうと

```text
DeviceActor = 処理担当
JobActor    = 状態担当
```

この分離が大事である。

---

# 13. 実務で重要な考え方

良い設計は、状態管理と実処理を分ける設計である。

```text
状態管理
   ↓
JobActor

実処理
   ↓
DeviceActor
```

## 悪い設計

```text
1つのActorで全部やる
```

## 何が起きるか

```text
状態も処理も通信も再送も混ざる
見通しが悪くなる
障害時の切り分けが難しい
変更しづらくなる
```

## 分けるとどう良いか

```text
責務が明確になる
テストしやすい
ログが読みやすい
復旧方針を立てやすい
```

---

# 14. あなたの案件との関係

以前話していた

```text
item_nas_status
file_nas_status
```

も、そのまま状態遷移として考えられる。

## 例

```text
0
 ↓
1
 ↓
2
 ↓
3
```

これは、

```text
ある処理が段階的に進んでいる
```

ことを表している。

## Pekkoで考えると

```text
StatusActor
```

のようなActorが状態を持ち、

```text
イベントを受けて
0 -> 1 -> 2 -> 3
と遷移する
```

形にできる。

## 図にすると

```text
UpdateStatus(1)      UpdateStatus(2)      UpdateStatus(3)
       |                    |                    |
       v                    v                    v
StatusActor(0) -> StatusActor(1) -> StatusActor(2) -> StatusActor(3)
```

こう捉えると、DBのステータス列も「ただの数値」ではなく「状態機械の現在地」に見えてくる。

---

# 15. まとめ

状態遷移とは、

```text
現在状態
   +
イベント
   ↓
次状態
```

である。

Pekkoでは、

```text
Actor = 状態機械
```

として設計すると理解しやすい。

特に大事なのは次の3点である。

```text
1. 今どこにいるかを状態として持つ
2. 許可された遷移だけを通す
3. 状態管理の責務をActorに持たせる
```

実務では、

```text
状態管理
```

こそがActorの最も重要な責務の1つである。

最後に図でまとめるとこうなる。

```text
現在状態 --イベント--> 次状態
     ^                      |
     |                      v
   Actor がその遷移を管理する
```

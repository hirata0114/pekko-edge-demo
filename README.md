# Pekko Edge Demos

中央集権型から分散自律型へ寄せるための、Apache Pekko Typed Actor学習用デモ集です。

## Projects

```text
demo1-local/
  1つのJavaプロセス内で Cloud / Edge / Device の役割をActorで分ける

demo2-remote/
  Cloud と Edge を別Javaプロセスに分け、Pekko Remoteで通信する

demo3-edge-local-store/
  機器内Edgeが自律処理し、LocalStore / LocalOutboxに保存してからCloud同期する
```

## 目指す方向

```text
中央集権型:
  Cloudが全部判断・処理する

分散自律型:
  機器内Edgeが判断・処理する
  Cloudは管理・同期・設定配布に寄せる
```

今回の想定では、Edge同士でクラスタを組んで1つの処理を分散実行するより、**機器ごとに独立したEdgeが自律処理する構成**を優先します。

## 推奨して見る順番

1. `demo1-local`
2. `demo2-remote`
3. `demo3-edge-local-store`

## Run demo3

```bash
cd demo3-edge-local-store
mvn clean compile exec:java
```

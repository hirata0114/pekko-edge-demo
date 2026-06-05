package com.example.demo;

import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public class CloudSyncActor extends AbstractBehavior<Protocol.SyncCommand> {
    private final String vehicleId;
    private final LocalStore localStore;
    private final CloudClient cloudClient;

    public static Behavior<Protocol.SyncCommand> create(String vehicleId, LocalStore localStore, CloudClient cloudClient) {
        return Behaviors.setup(context ->
                Behaviors.withTimers(timers -> {
                    timers.startTimerAtFixedRate(Protocol.Tick.INSTANCE, Duration.ofSeconds(2));
                    return new CloudSyncActor(context, vehicleId, localStore, cloudClient);
                })
        );
    }

    private CloudSyncActor(ActorContext<Protocol.SyncCommand> context, String vehicleId, LocalStore localStore, CloudClient cloudClient) {
        super(context);
        this.vehicleId = vehicleId;
        this.localStore = localStore;
        this.cloudClient = cloudClient;
    }

    @Override
    public Receive<Protocol.SyncCommand> createReceive() {
        return newReceiveBuilder()
                .onMessageEquals(Protocol.Tick.INSTANCE, this::onTick)
                .build();
    }

    private Behavior<Protocol.SyncCommand> onTick() {
        Instant now = Instant.now();
        List<LocalStore.OutboxItem> dueItems = localStore.findRetryableOutbox(now);
        long unsentCount = localStore.countUnsentOutbox();

        if (unsentCount == 0) {
            getContext().getLog().info("[CloudSync:{}] 未送信結果なし", vehicleId);
            return this;
        }

        if (dueItems.isEmpty()) {
            getContext().getLog().info("[CloudSync:{}] 未送信結果は{}件ありますが、まだ再送時刻ではありません", vehicleId, unsentCount);
            return this;
        }

        for (LocalStore.OutboxItem item : dueItems) {
            CloudClient.SendResult result = cloudClient.send(item);
            if (result.success()) {
                getContext().getLog().info("[CloudSync:{}] Cloud同期成功: jobId={}, deviceId={}, attempts={}",
                        vehicleId, item.jobId(), item.deviceId(), item.attempts() + 1);
                localStore.markOutboxSent(item.jobId());
            } else {
                int nextAttempt = item.attempts() + 1;
                Instant nextRetryAt = now.plus(retryDelay(nextAttempt));
                getContext().getLog().warn("[CloudSync:{}] Cloud同期失敗: jobId={}, reason={}, nextRetryAt={}",
                        vehicleId, item.jobId(), result.error(), nextRetryAt);
                localStore.markOutboxRetryLater(item.jobId(), result.error(), nextRetryAt);
            }
        }
        return this;
    }

    private Duration retryDelay(int attempt) {
        long seconds = Math.min(16, (long) Math.pow(2, Math.max(0, attempt - 1)));
        return Duration.ofSeconds(seconds);
    }
}

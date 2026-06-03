package com.example.demo;

import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

import java.time.Duration;
import java.util.List;

public class CloudSyncActor extends AbstractBehavior<Protocol.SyncCommand> {
    private final String vehicleId;
    private final LocalStore localStore;
    private final boolean cloudOnline;

    public static Behavior<Protocol.SyncCommand> create(String vehicleId, LocalStore localStore, boolean cloudOnline) {
        return Behaviors.setup(context ->
                Behaviors.withTimers(timers -> {
                    timers.startTimerAtFixedRate(Protocol.Tick.INSTANCE, Duration.ofSeconds(2));
                    return new CloudSyncActor(context, vehicleId, localStore, cloudOnline);
                })
        );
    }

    private CloudSyncActor(ActorContext<Protocol.SyncCommand> context, String vehicleId, LocalStore localStore, boolean cloudOnline) {
        super(context);
        this.vehicleId = vehicleId;
        this.localStore = localStore;
        this.cloudOnline = cloudOnline;
    }

    @Override
    public Receive<Protocol.SyncCommand> createReceive() {
        return newReceiveBuilder()
                .onMessageEquals(Protocol.Tick.INSTANCE, this::onTick)
                .build();
    }

    private Behavior<Protocol.SyncCommand> onTick() {
        List<LocalStore.OutboxItem> unsent = localStore.findUnsentOutbox();
        if (unsent.isEmpty()) {
            getContext().getLog().info("[CloudSync:{}] 未送信結果なし", vehicleId);
            return this;
        }

        if (!cloudOnline) {
            getContext().getLog().warn("[CloudSync:{}] Cloud offline。{}件をLocal Outboxに残します", vehicleId, unsent.size());
            return this;
        }

        for (LocalStore.OutboxItem item : unsent) {
            getContext().getLog().info("[CloudSync:{}] Cloudへ同期: jobId={}, deviceId={}, result={}",
                    vehicleId, item.jobId(), item.deviceId(), item.resultText());
            localStore.markOutboxSent(item.jobId());
        }
        return this;
    }
}

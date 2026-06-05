package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

import java.util.HashMap;
import java.util.Map;

public class EdgeNode extends AbstractBehavior<Protocol.EdgeCommand> {
    private final String vehicleId;
    private final LocalStore localStore;
    private final Map<String, ActorRef<Protocol.DeviceCommand>> devices = new HashMap<>();

    public static Behavior<Protocol.EdgeCommand> create(String vehicleId, LocalStore localStore) {
        return Behaviors.setup(context -> new EdgeNode(context, vehicleId, localStore));
    }

    private EdgeNode(ActorContext<Protocol.EdgeCommand> context, String vehicleId, LocalStore localStore) {
        super(context);
        this.vehicleId = vehicleId;
        this.localStore = localStore;
    }

    @Override
    public Receive<Protocol.EdgeCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(Protocol.SubmitJobFromCloud.class, this::onSubmitJobFromCloud)
                .onMessage(Protocol.JobFinished.class, this::onJobFinished)
                .onMessage(Protocol.JobFailed.class, this::onJobFailed)
                .build();
    }

    private Behavior<Protocol.EdgeCommand> onSubmitJobFromCloud(Protocol.SubmitJobFromCloud command) {
        if (localStore.jobAlreadyExists(command.jobId())) {
            getContext().getLog().warn("[Edge:{}] 既存ジョブのためスキップ: jobId={}", vehicleId, command.jobId());
            return this;
        }

        getContext().getLog().info("[Edge:{}] Cloudからジョブ受信: jobId={}, deviceId={}", vehicleId, command.jobId(), command.deviceId());
        localStore.saveJobStatus(command.jobId(), command.deviceId(), "QUEUED", command.payload());

        ActorRef<Protocol.DeviceCommand> device = devices.computeIfAbsent(command.deviceId(), deviceId ->
                getContext().spawn(DeviceActor.create(deviceId), "device-" + sanitize(deviceId))
        );

        ActorRef<Protocol.JobCommand> job = getContext().spawn(
                JobActor.create(localStore, device),
                "job-" + sanitize(command.jobId())
        );
        job.tell(new Protocol.StartJob(command.jobId(), command.deviceId(), command.payload(), getContext().getSelf()));
        return this;
    }

    private Behavior<Protocol.EdgeCommand> onJobFinished(Protocol.JobFinished command) {
        getContext().getLog().info("[Edge:{}] ジョブ完了: jobId={}。Cloud同期はCloudSyncActorが非同期で行います", vehicleId, command.jobId());
        return this;
    }

    private Behavior<Protocol.EdgeCommand> onJobFailed(Protocol.JobFailed command) {
        getContext().getLog().warn("[Edge:{}] ジョブ失敗: jobId={}, reason={}", vehicleId, command.jobId(), command.reason());
        localStore.saveJobStatus(command.jobId(), command.deviceId(), "FAILED", command.reason());
        return this;
    }

    private String sanitize(String value) {
        return value.replaceAll("[^a-zA-Z0-9_-]", "-");
    }
}

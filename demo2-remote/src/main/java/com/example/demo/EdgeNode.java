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
    private final String edgeId;
    private final ActorRef<Protocol.DeviceTaskFinished> deviceResultAdapter;
    private final Map<String, ActorRef<Protocol.JobResult>> replyToCloudByJobId = new HashMap<>();
    private final Map<String, ActorRef<Protocol.DeviceCommand>> devices = new HashMap<>();

    public static Behavior<Protocol.EdgeCommand> create(String edgeId) {
        return Behaviors.setup(context -> new EdgeNode(context, edgeId));
    }

    private EdgeNode(ActorContext<Protocol.EdgeCommand> context, String edgeId) {
        super(context);
        this.edgeId = edgeId;
        this.deviceResultAdapter = context.messageAdapter(Protocol.DeviceTaskFinished.class, Protocol.DeviceResultArrived::new);
    }

    @Override
    public Receive<Protocol.EdgeCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(Protocol.ProcessJob.class, this::onProcessJob)
                .onMessage(Protocol.DeviceResultArrived.class, this::onDeviceResultArrived)
                .build();
    }

    private Behavior<Protocol.EdgeCommand> onProcessJob(Protocol.ProcessJob command) {
        getContext().getLog().info("[Edge:{}] Cloudからジョブ受信: jobId={}, deviceId={}", edgeId, command.jobId(), command.deviceId());

        replyToCloudByJobId.put(command.jobId(), command.replyToCloud());

        ActorRef<Protocol.DeviceCommand> device = devices.computeIfAbsent(command.deviceId(), deviceId ->
                getContext().spawn(DeviceActor.create(deviceId), "device-" + deviceId)
        );

        device.tell(new Protocol.RunTask(command.jobId(), command.payload(), deviceResultAdapter));
        return this;
    }

    private Behavior<Protocol.EdgeCommand> onDeviceResultArrived(Protocol.DeviceResultArrived message) {
        Protocol.DeviceTaskFinished result = message.result();
        getContext().getLog().info("[Edge:{}] デバイス処理完了: jobId={}, deviceId={}", edgeId, result.jobId(), result.deviceId());

        ActorRef<Protocol.JobResult> replyToCloud = replyToCloudByJobId.remove(result.jobId());
        if (replyToCloud != null) {
            replyToCloud.tell(new Protocol.JobResult(result.jobId(), edgeId, result.resultText()));
        }
        return this;
    }
}

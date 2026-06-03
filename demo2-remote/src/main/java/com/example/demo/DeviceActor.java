package com.example.demo;

import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

import java.time.Duration;

public class DeviceActor extends AbstractBehavior<Protocol.DeviceCommand> {
    private final String deviceId;

    public static Behavior<Protocol.DeviceCommand> create(String deviceId) {
        return Behaviors.setup(context -> new DeviceActor(context, deviceId));
    }

    private DeviceActor(ActorContext<Protocol.DeviceCommand> context, String deviceId) {
        super(context);
        this.deviceId = deviceId;
    }

    @Override
    public Receive<Protocol.DeviceCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(Protocol.RunTask.class, this::onRunTask)
                .onMessage(Protocol.CompleteTask.class, this::onCompleteTask)
                .build();
    }

    private Behavior<Protocol.DeviceCommand> onRunTask(Protocol.RunTask command) {
        getContext().getLog().info("[Device:{}] 処理開始: jobId={}, payload={}", deviceId, command.jobId(), command.payload());

        getContext().scheduleOnce(
                Duration.ofMillis(800),
                getContext().getSelf(),
                new Protocol.CompleteTask(command.jobId(), command.payload(), command.replyToEdge())
        );
        return this;
    }

    private Behavior<Protocol.DeviceCommand> onCompleteTask(Protocol.CompleteTask command) {
        String result = "device=" + deviceId + " が payload='" + command.payload() + "' を処理しました";
        command.replyToEdge().tell(new Protocol.DeviceTaskFinished(command.jobId(), deviceId, result));
        return this;
    }
}

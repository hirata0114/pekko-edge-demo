package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

public class JobActor extends AbstractBehavior<Protocol.JobCommand> {
    private final LocalStore localStore;
    private final ActorRef<Protocol.DeviceCommand> device;
    private final ActorRef<Protocol.DeviceTaskFinished> deviceResultAdapter;

    public static Behavior<Protocol.JobCommand> create(LocalStore localStore, ActorRef<Protocol.DeviceCommand> device) {
        return Behaviors.setup(context -> new JobActor(context, localStore, device));
    }

    private JobActor(ActorContext<Protocol.JobCommand> context, LocalStore localStore, ActorRef<Protocol.DeviceCommand> device) {
        super(context);
        this.localStore = localStore;
        this.device = device;
        this.deviceResultAdapter = context.messageAdapter(Protocol.DeviceTaskFinished.class, Protocol.DeviceResultArrived::new);
    }

    @Override
    public Receive<Protocol.JobCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(Protocol.StartJob.class, this::onStartJob)
                .onMessage(Protocol.DeviceResultArrived.class, this::onDeviceResultArrived)
                .build();
    }

    private Behavior<Protocol.JobCommand> onStartJob(Protocol.StartJob command) {
        getContext().getLog().info("[Job:{}] RUNNING", command.jobId());
        localStore.saveJobStatus(command.jobId(), command.deviceId(), "RUNNING", command.payload());
        device.tell(new Protocol.RunTask(command.jobId(), command.payload(), deviceResultAdapter));
        return running(command.replyToEdge());
    }

    private Behavior<Protocol.JobCommand> running(ActorRef<Protocol.EdgeCommand> replyToEdge) {
        return new AbstractBehavior<Protocol.JobCommand>(getContext()) {
            @Override
            public Receive<Protocol.JobCommand> createReceive() {
                return newReceiveBuilder()
                        .onMessage(Protocol.DeviceResultArrived.class, message -> {
                            Protocol.DeviceTaskFinished result = message.result();
                            localStore.saveJobStatus(result.jobId(), result.deviceId(), "COMPLETED", result.resultText());
                            localStore.addOutbox(result.jobId(), result.deviceId(), result.resultText());
                            getContext().getLog().info("[Job:{}] COMPLETED。結果をLocal Outboxへ保存", result.jobId());
                            replyToEdge.tell(new Protocol.JobFinished(result.jobId(), result.deviceId(), result.resultText()));
                            return Behaviors.stopped();
                        })
                        .build();
            }
        };
    }

    private Behavior<Protocol.JobCommand> onDeviceResultArrived(Protocol.DeviceResultArrived ignored) {
        return this;
    }
}

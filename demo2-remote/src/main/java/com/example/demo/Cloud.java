package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

public class Cloud extends AbstractBehavior<Protocol.CloudCommand> {
    private final ActorRef<Protocol.EdgeCommand> edgeNode;
    private final ActorRef<Protocol.JobResult> edgeResultAdapter;

    public static Behavior<Protocol.CloudCommand> create(ActorRef<Protocol.EdgeCommand> edgeNode) {
        return Behaviors.setup(context -> new Cloud(context, edgeNode));
    }

    private Cloud(ActorContext<Protocol.CloudCommand> context, ActorRef<Protocol.EdgeCommand> edgeNode) {
        super(context);
        this.edgeNode = edgeNode;
        this.edgeResultAdapter = context.messageAdapter(Protocol.JobResult.class, Protocol.EdgeResultArrived::new);
    }

    @Override
    public Receive<Protocol.CloudCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(Protocol.SubmitJob.class, this::onSubmitJob)
                .onMessage(Protocol.EdgeResultArrived.class, this::onEdgeResultArrived)
                .build();
    }

    private Behavior<Protocol.CloudCommand> onSubmitJob(Protocol.SubmitJob command) {
        getContext().getLog().info("[Cloud] ジョブ指令: jobId={}, deviceId={}, payload={}", command.jobId(), command.deviceId(), command.payload());
        edgeNode.tell(new Protocol.ProcessJob(command.jobId(), command.deviceId(), command.payload(), edgeResultAdapter));
        return this;
    }

    private Behavior<Protocol.CloudCommand> onEdgeResultArrived(Protocol.EdgeResultArrived message) {
        Protocol.JobResult result = message.result();
        getContext().getLog().info("[Cloud] Edgeから結果受信: jobId={}, edgeId={}, result={}", result.jobId(), result.edgeId(), result.resultText());
        return this;
    }
}

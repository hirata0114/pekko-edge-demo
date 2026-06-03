package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws Exception {
        ActorSystem<Cloud.Command> system = ActorSystem.create(Cloud.create(), "pekko-edge-demo");

        system.tell(new Cloud.SubmitJob("job-001", "device-A", "画像解析"));
        system.tell(new Cloud.SubmitJob("job-002", "device-B", "ログ圧縮"));
        system.tell(new Cloud.SubmitJob("job-003", "device-A", "異常検知"));

        Thread.sleep(5000);
        system.terminate();
    }

    /**
     * Cloud側。
     * 実処理はしない。Edgeへ指令を出し、結果だけ受け取る。
     */
    public static class Cloud extends AbstractBehavior<Cloud.Command> {
        public interface Command {}

        public record SubmitJob(String jobId, String deviceId, String payload) implements Command {}

        private record EdgeResultArrived(EdgeNode.JobResult result) implements Command {}

        private final ActorRef<EdgeNode.Command> edgeNode;
        private final ActorRef<EdgeNode.JobResult> edgeResultAdapter;

        public static Behavior<Command> create() {
            return Behaviors.setup(Cloud::new);
        }

        private Cloud(ActorContext<Command> context) {
            super(context);
            this.edgeNode = context.spawn(EdgeNode.create("edge-tokyo-1"), "edge-tokyo-1");
            this.edgeResultAdapter = context.messageAdapter(EdgeNode.JobResult.class, EdgeResultArrived::new);
        }

        @Override
        public Receive<Command> createReceive() {
            return newReceiveBuilder()
                    .onMessage(SubmitJob.class, this::onSubmitJob)
                    .onMessage(EdgeResultArrived.class, this::onEdgeResultArrived)
                    .build();
        }

        private Behavior<Command> onSubmitJob(SubmitJob command) {
            getContext().getLog().info("[Cloud] ジョブ指令: jobId={}, deviceId={}, payload={}", command.jobId, command.deviceId, command.payload);
            edgeNode.tell(new EdgeNode.ProcessJob(command.jobId, command.deviceId, command.payload, edgeResultAdapter));
            return this;
        }

        private Behavior<Command> onEdgeResultArrived(EdgeResultArrived message) {
            EdgeNode.JobResult result = message.result;
            getContext().getLog().info("[Cloud] Edgeから結果受信: jobId={}, edgeId={}, result={}", result.jobId(), result.edgeId(), result.resultText());
            return this;
        }
    }

    /**
     * Edge側。
     * Cloudから命令を受け、DeviceActorへ処理を振る。
     * 通信断に備えるなら、ここにLocalDB/LocalQueueを追加する。
     */
    public static class EdgeNode extends AbstractBehavior<EdgeNode.Command> {
        public interface Command {}

        public record ProcessJob(
                String jobId,
                String deviceId,
                String payload,
                ActorRef<JobResult> replyToCloud
        ) implements Command {}

        public record JobResult(String jobId, String edgeId, String resultText) {}

        private record DeviceResultArrived(DeviceActor.DeviceTaskFinished result) implements Command {}

        private final String edgeId;
        private final ActorRef<DeviceActor.DeviceTaskFinished> deviceResultAdapter;
        private final Map<String, ActorRef<JobResult>> replyToCloudByJobId = new HashMap<>();
        private final Map<String, ActorRef<DeviceActor.Command>> devices = new HashMap<>();

        public static Behavior<Command> create(String edgeId) {
            return Behaviors.setup(context -> new EdgeNode(context, edgeId));
        }

        private EdgeNode(ActorContext<Command> context, String edgeId) {
            super(context);
            this.edgeId = edgeId;
            this.deviceResultAdapter = context.messageAdapter(DeviceActor.DeviceTaskFinished.class, DeviceResultArrived::new);
        }

        @Override
        public Receive<Command> createReceive() {
            return newReceiveBuilder()
                    .onMessage(ProcessJob.class, this::onProcessJob)
                    .onMessage(DeviceResultArrived.class, this::onDeviceResultArrived)
                    .build();
        }

        private Behavior<Command> onProcessJob(ProcessJob command) {
            getContext().getLog().info("[Edge:{}] ジョブ受信: jobId={}, deviceId={}", edgeId, command.jobId, command.deviceId);

            replyToCloudByJobId.put(command.jobId, command.replyToCloud);

            ActorRef<DeviceActor.Command> device = devices.computeIfAbsent(command.deviceId, deviceId ->
                    getContext().spawn(DeviceActor.create(deviceId), "device-" + deviceId)
            );

            device.tell(new DeviceActor.RunTask(command.jobId, command.payload, deviceResultAdapter));
            return this;
        }

        private Behavior<Command> onDeviceResultArrived(DeviceResultArrived message) {
            DeviceActor.DeviceTaskFinished result = message.result;
            getContext().getLog().info("[Edge:{}] デバイス処理完了: jobId={}, deviceId={}", edgeId, result.jobId(), result.deviceId());

            ActorRef<JobResult> replyToCloud = replyToCloudByJobId.remove(result.jobId());
            if (replyToCloud != null) {
                replyToCloud.tell(new JobResult(result.jobId(), edgeId, result.resultText()));
            }
            return this;
        }
    }

    /**
     * デバイス側。
     * 実際の処理を担当するActor。
     */
    public static class DeviceActor extends AbstractBehavior<DeviceActor.Command> {
        public interface Command {}

        public record RunTask(String jobId, String payload, ActorRef<DeviceTaskFinished> replyToEdge) implements Command {}

        public record CompleteTask(String jobId, String payload, ActorRef<DeviceTaskFinished> replyToEdge) implements Command {}

        public record DeviceTaskFinished(String jobId, String deviceId, String resultText) {}

        private final String deviceId;

        public static Behavior<Command> create(String deviceId) {
            return Behaviors.setup(context -> new DeviceActor(context, deviceId));
        }

        private DeviceActor(ActorContext<Command> context, String deviceId) {
            super(context);
            this.deviceId = deviceId;
        }

        @Override
        public Receive<Command> createReceive() {
            return newReceiveBuilder()
                    .onMessage(RunTask.class, this::onRunTask)
                    .onMessage(CompleteTask.class, this::onCompleteTask)
                    .build();
        }

        private Behavior<Command> onRunTask(RunTask command) {
            getContext().getLog().info("[Device:{}] 処理開始: jobId={}, payload={}", deviceId, command.jobId, command.payload);

            getContext().scheduleOnce(
                    Duration.ofMillis(800),
                    getContext().getSelf(),
                    new CompleteTask(command.jobId, command.payload, command.replyToEdge)
            );
            return this;
        }

        private Behavior<Command> onCompleteTask(CompleteTask command) {
            String result = "device=" + deviceId + " が payload='" + command.payload + "' を処理しました";
            command.replyToEdge.tell(new DeviceTaskFinished(command.jobId, deviceId, result));
            return this;
        }
    }
}

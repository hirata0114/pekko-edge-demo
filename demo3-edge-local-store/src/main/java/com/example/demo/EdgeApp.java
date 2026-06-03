package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.javadsl.Behaviors;

import java.nio.file.Path;

public class EdgeApp {
    public static void main(String[] args) throws Exception {
        String vehicleId = envOrDefault("VEHICLE_ID", "vehicle-001");
        boolean cloudOnline = Boolean.parseBoolean(envOrDefault("CLOUD_ONLINE", "true"));
        LocalStore localStore = new LocalStore(Path.of("edge-data", vehicleId));

        ActorSystem<Void> system = ActorSystem.create(
                Behaviors.setup(context -> {
                    ActorRef<Protocol.EdgeCommand> edgeNode = context.spawn(EdgeNode.create(vehicleId, localStore), "edge-node");
                    context.spawn(CloudSyncActor.create(vehicleId, localStore, cloudOnline), "cloud-sync");

                    context.getLog().info("[EdgeApp] vehicleId={}", vehicleId);
                    context.getLog().info("[EdgeApp] cloudOnline={}", cloudOnline);
                    context.getLog().info("[EdgeApp] jobsFile={}", localStore.jobsFile().toAbsolutePath());
                    context.getLog().info("[EdgeApp] outboxFile={}", localStore.outboxFile().toAbsolutePath());

                    edgeNode.tell(new Protocol.SubmitJobFromCloud("job-001", "camera-front", "画像解析"));
                    edgeNode.tell(new Protocol.SubmitJobFromCloud("job-002", "lidar-main", "点群前処理"));
                    edgeNode.tell(new Protocol.SubmitJobFromCloud("job-003", "camera-front", "異常検知"));
                    return Behaviors.empty();
                }),
                "VehicleEdgeSystem"
        );

        Thread.sleep(7000);
        system.terminate();
    }

    private static String envOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}

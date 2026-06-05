package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.javadsl.Behaviors;

import java.nio.file.Path;

public class EdgeApp {
    public static void main(String[] args) throws Exception {
        String vehicleId = envOrDefault("VEHICLE_ID", "vehicle-001");
        boolean submitDemoJobs = Boolean.parseBoolean(envOrDefault("SUBMIT_DEMO_JOBS", "true"));
        boolean cloudOnline = Boolean.parseBoolean(envOrDefault("CLOUD_ONLINE", "true"));
        int cloudFailsBeforeSuccess = Integer.parseInt(envOrDefault("CLOUD_FAILS_BEFORE_SUCCESS", "2"));
        long runMillis = Long.parseLong(envOrDefault("RUN_MILLIS", "15000"));

        LocalStore localStore = new LocalStore(Path.of("edge-data", vehicleId));
        CloudClient cloudClient = new CloudClient(cloudOnline, cloudFailsBeforeSuccess);

        ActorSystem<Void> system = ActorSystem.create(
                Behaviors.setup(context -> {
                    ActorRef<Protocol.EdgeCommand> edgeNode = context.spawn(EdgeNode.create(vehicleId, localStore), "edge-node");
                    context.spawn(CloudSyncActor.create(vehicleId, localStore, cloudClient), "cloud-sync");

                    context.getLog().info("[EdgeApp] vehicleId={}", vehicleId);
                    context.getLog().info("[EdgeApp] submitDemoJobs={}", submitDemoJobs);
                    context.getLog().info("[EdgeApp] cloudOnline={}", cloudOnline);
                    context.getLog().info("[EdgeApp] cloudFailsBeforeSuccess={}", cloudFailsBeforeSuccess);
                    context.getLog().info("[EdgeApp] jobsFile={}", localStore.jobsFile().toAbsolutePath());
                    context.getLog().info("[EdgeApp] outboxFile={}", localStore.outboxFile().toAbsolutePath());

                    if (submitDemoJobs) {
                        edgeNode.tell(new Protocol.SubmitJobFromCloud("job-001", "camera-front", "画像解析"));
                        edgeNode.tell(new Protocol.SubmitJobFromCloud("job-002", "lidar-main", "点群前処理"));
                        edgeNode.tell(new Protocol.SubmitJobFromCloud("job-003", "camera-front", "異常検知"));
                    }
                    return Behaviors.empty();
                }),
                "VehicleEdgeSystem"
        );

        Thread.sleep(runMillis);
        system.terminate();
    }

    private static String envOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}

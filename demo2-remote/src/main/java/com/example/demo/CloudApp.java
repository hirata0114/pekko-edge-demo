package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorRefResolver;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.javadsl.Behaviors;

import java.nio.file.Files;
import java.nio.file.Path;

public class CloudApp {
    public static void main(String[] args) throws Exception {
        String edgeRefString = args.length > 0
                ? args[0]
                : Files.readString(Path.of("target", "edge-ref.txt")).trim();

        ActorSystem<Protocol.CloudCommand> system = ActorSystem.create(
                Behaviors.setup(ctx -> {
                    ActorRef<Protocol.EdgeCommand> edgeNode = ActorRefResolver.get(ctx.getSystem()).resolveActorRef(edgeRefString);
                    return Cloud.create(edgeNode);
                }),
                "CloudSystem",
                AppConfig.remoteConfig(25521)
        );

        system.tell(new Protocol.SubmitJob("job-001", "device-A", "画像解析"));
        system.tell(new Protocol.SubmitJob("job-002", "device-B", "ログ圧縮"));
        system.tell(new Protocol.SubmitJob("job-003", "device-A", "異常検知"));

        Thread.sleep(5000);
        system.terminate();
    }
}

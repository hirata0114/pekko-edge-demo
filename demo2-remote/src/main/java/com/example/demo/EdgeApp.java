package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorRefResolver;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.javadsl.Behaviors;

import java.nio.file.Files;
import java.nio.file.Path;

public class EdgeApp {
    public static void main(String[] args) {
        ActorSystem<Void> system = ActorSystem.create(
                Behaviors.setup(context -> {
                    ActorRef<Protocol.EdgeCommand> edgeNode = context.spawn(EdgeNode.create("edge-tokyo-1"), "edge-node");

                    String edgeRef = ActorRefResolver.get(context.getSystem()).toSerializationFormat(edgeNode);
                    Path output = Path.of("target", "edge-ref.txt");
                    try {
                        Files.createDirectories(output.getParent());
                        Files.writeString(output, edgeRef);
                    } catch (Exception e) {
                        throw new RuntimeException("Failed to write edge-ref.txt", e);
                    }

                    context.getLog().info("[EdgeApp] EdgeNode起動完了");
                    context.getLog().info("[EdgeApp] Edge ActorRef = {}", edgeRef);
                    context.getLog().info("[EdgeApp] target/edge-ref.txt にEdge ActorRefを書き込みました");
                    context.getLog().info("[EdgeApp] このプロセスは起動したままにしてください");

                    return Behaviors.empty();
                }),
                "EdgeSystem",
                AppConfig.remoteConfig(25520)
        );
    }
}

package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;

public final class Protocol {
    private Protocol() {}

    public interface CloudCommand extends CborSerializable {}
    public interface EdgeCommand extends CborSerializable {}
    public interface DeviceCommand extends CborSerializable {}

    public record SubmitJob(String jobId, String deviceId, String payload) implements CloudCommand {}

    public record ProcessJob(
            String jobId,
            String deviceId,
            String payload,
            ActorRef<JobResult> replyToCloud
    ) implements EdgeCommand {}

    public record JobResult(String jobId, String edgeId, String resultText) implements CborSerializable {}

    public record RunTask(
            String jobId,
            String payload,
            ActorRef<DeviceTaskFinished> replyToEdge
    ) implements DeviceCommand {}

    public record CompleteTask(
            String jobId,
            String payload,
            ActorRef<DeviceTaskFinished> replyToEdge
    ) implements DeviceCommand {}

    public record DeviceTaskFinished(String jobId, String deviceId, String resultText) implements CborSerializable {}

    public record EdgeResultArrived(JobResult result) implements CloudCommand {}
    public record DeviceResultArrived(DeviceTaskFinished result) implements EdgeCommand {}
}

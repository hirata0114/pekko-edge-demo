package com.example.demo;

import org.apache.pekko.actor.typed.ActorRef;

public final class Protocol {
    private Protocol() {}

    public interface EdgeCommand {}
    public interface JobCommand {}
    public interface DeviceCommand {}
    public interface SyncCommand {}

    public record SubmitJobFromCloud(String jobId, String deviceId, String payload) implements EdgeCommand {}
    public record JobFinished(String jobId, String deviceId, String resultText) implements EdgeCommand {}
    public record JobFailed(String jobId, String deviceId, String reason) implements EdgeCommand {}

    public record StartJob(String jobId, String deviceId, String payload, ActorRef<EdgeCommand> replyToEdge) implements JobCommand {}
    public record DeviceResultArrived(DeviceTaskFinished result) implements JobCommand {}

    public record RunTask(String jobId, String payload, ActorRef<DeviceTaskFinished> replyToJob) implements DeviceCommand {}
    public record CompleteTask(String jobId, String payload, ActorRef<DeviceTaskFinished> replyToJob) implements DeviceCommand {}
    public record DeviceTaskFinished(String jobId, String deviceId, String resultText) {}

    public enum Tick implements SyncCommand { INSTANCE }
}

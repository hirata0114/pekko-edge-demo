package com.example.demo;

import java.util.HashMap;
import java.util.Map;

public final class CloudClient {
    private final boolean cloudOnline;
    private final int failsBeforeSuccess;
    private final Map<String, Integer> attemptsByJob = new HashMap<>();

    public CloudClient(boolean cloudOnline, int failsBeforeSuccess) {
        this.cloudOnline = cloudOnline;
        this.failsBeforeSuccess = failsBeforeSuccess;
    }

    public SendResult send(LocalStore.OutboxItem item) {
        if (!cloudOnline) {
            return SendResult.sendFailure("Cloudに接続できません（オフライン想定）");
        }

        int attempt = attemptsByJob.merge(item.jobId(), 1, Integer::sum);
        if (attempt <= failsBeforeSuccess) {
            return SendResult.sendFailure("一時的な送信失敗を再現しています。試行回数=" + attempt);
        }

        return SendResult.sendSuccess();
    }

    public record SendResult(boolean success, String error) {
        public static SendResult sendSuccess() {
            return new SendResult(true, "");
        }
        public static SendResult sendFailure(String error) {
            return new SendResult(false, error);
        }
    }
}

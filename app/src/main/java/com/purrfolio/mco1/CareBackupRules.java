package com.purrfolio.mco1;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 10.1 Offline Care Mode, backup only: which care logs saved on this phone still need copying to
 * users/{uid}/careLogs/{id}, and the fields to copy. The fields follow the careLogs rules in
 * firestore.rules (4.x care logging), so a log the rules would reject is reported here instead of
 * being sent. Plain Java with org.json, so CareBackupRulesTest runs on the JVM.
 *
 * Logs are only copied up once. Edits and deletes made later stay on this phone.
 */
public final class CareBackupRules {
    private CareBackupRules() { }

    /** Set on a local log once it is in the cloud: the uid of the account it was copied to. */
    public static final String UPLOADED_TO = "backupUid";
    /** Set on a local log that can't be copied: why, in words for the user. It is not retried. */
    public static final String SKIPPED = "backupSkipped";

    static final List<String> KINDS = Arrays.asList("Feeding", "Medication", "Vitamins", "Water", "Playtime",
            "Grooming", "Vet Visit", "Other", "Observation");
    /** Voice logs of these kinds need an amount (careLogs rules). */
    static final List<String> AMOUNT_KINDS = Arrays.asList("Feeding", "Medication", "Vitamins", "Water");
    private static final String ID_PATTERN = "[A-Za-z0-9_-]{1,128}";
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    /** Either the fields to save, or the reason the log can't be backed up. */
    public static final class Result {
        public final Map<String, Object> fields;
        public final String problem;
        private Result(Map<String, Object> fields, String problem) { this.fields = fields; this.problem = problem; }
        public boolean ok() { return problem == null; }
    }

    public static boolean isPending(JSONObject log) {
        return log != null && log.optString(UPLOADED_TO).isEmpty() && log.optString(SKIPPED).isEmpty();
    }

    public static int pendingCount(List<JSONObject> logs) {
        int n = 0;
        if (logs != null) for (JSONObject log : logs) if (isPending(log)) n++;
        return n;
    }

    public static int skippedCount(List<JSONObject> logs) {
        int n = 0;
        if (logs != null) for (JSONObject log : logs) if (log != null && !log.optString(SKIPPED).isEmpty()) n++;
        return n;
    }

    /**
     * The careLogs document for a local log, without createdAt and updatedAt: those must be the server's
     * time, so the uploader adds them. petName is the pet's current name, used when the log has none.
     */
    public static Result toCloud(JSONObject log, String petName, String deviceId, long nowMillis) {
        if (log == null) return fail("This care log is empty.");
        String id = log.optString("id").trim();
        String petId = log.optString("petId").trim();
        if (!id.matches(ID_PATTERN) || !petId.matches(ID_PATTERN)) return fail("This care log isn't linked to a pet.");

        String name = log.optString("pet").trim();
        if (name.isEmpty()) name = petName == null ? "" : petName.trim();
        if (name.isEmpty()) return fail("This care log has no pet name.");

        String kind = log.optString("kind").trim();
        if (!KINDS.contains(kind)) return fail("\"" + kind + "\" isn't an activity the cloud accepts.");

        String text = log.optString("text").trim();
        if (text.isEmpty()) return fail("This care log has no note.");

        String source = log.optString("source", "text").trim();
        if (source.isEmpty()) source = "text";
        if (!source.equals("text") && !source.equals("voice") && !source.equals("audio")) {
            return fail("This care log came from an unknown source.");
        }

        long occurredAt = log.optLong("occurredAt", 0);
        if (occurredAt <= 0) return fail("This care log has no time saved.");
        if (occurredAt > nowMillis + DAY_MS) return fail("This care log's time is in the future.");

        String amount = log.optString("amount").trim();
        String transcript = source.equals("voice") ? log.optString("transcript").trim() : "";
        if (source.equals("voice")) {
            if (transcript.isEmpty()) return fail("This voice log has no transcript.");
            if (AMOUNT_KINDS.contains(kind) && amount.isEmpty()) return fail("This voice log has no amount.");
        }

        long durationMs = 0;
        String audioDeviceId = "";
        if (source.equals("audio")) {
            durationMs = log.optLong("durationMs", 0);
            if (!kind.equals("Observation")) return fail("This recording isn't saved as an observation.");
            if (durationMs < 1000 || durationMs > 60000) return fail("This recording isn't between 1 and 60 seconds.");
            audioDeviceId = deviceId == null ? "" : deviceId;
            if (!audioDeviceId.matches(ID_PATTERN)) return fail("This phone has no recording ID.");
        }

        Map<String, Object> fields = new HashMap<>();
        fields.put("id", id);
        fields.put("petId", petId);
        fields.put("petName", cut(name, 120));
        fields.put("kind", kind);
        fields.put("text", cut(text, 4000));
        fields.put("source", source);
        fields.put("amount", cut(amount, 120));
        fields.put("transcript", cut(transcript, 4000));
        fields.put("occurredAt", occurredAt);
        fields.put("durationMs", durationMs);
        fields.put("audioDeviceId", audioDeviceId);
        fields.put("status", "ready");
        fields.put("revision", 1L);
        return new Result(fields, null);
    }

    private static Result fail(String problem) { return new Result(null, problem); }

    private static String cut(String value, int max) {
        String trimmed = value.length() > max ? value.substring(0, max) : value;
        return trimmed.trim();
    }
}

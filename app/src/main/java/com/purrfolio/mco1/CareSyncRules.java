package com.purrfolio.mco1;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * 10.1 Offline Care Mode, two-way sync: the decisions CareBackup needs to turn a local edit or
 * delete into a careLogs write the rules in firestore.rules will accept, and to merge a downloaded
 * careLogs document back into the local "logs" list without losing an unsent local change. Plain
 * Java with org.json, so CareSyncRulesTest runs on the JVM.
 *
 * A log is "synced" once it has a revision (set to 1 right after CareBackup's first upload). Only
 * synced logs can be updated or deleted in the cloud, so edits/deletes to a log that was never
 * uploaded just change it locally; the next upload sends the latest content.
 */
public final class CareSyncRules {
    private CareSyncRules() { }

    public static final String REVISION_KEY = "revision";
    public static final String STATUS_READY = "ready";
    public static final String STATUS_DELETING = "deleting";

    public static long revisionOf(JSONObject log) {
        return log == null ? 0 : log.optLong(REVISION_KEY, 0);
    }

    /** A log the cloud already has a copy of: an edit or delete needs an update, not a fresh create. */
    public static boolean isSynced(JSONObject log) {
        return revisionOf(log) > 0;
    }

    /**
     * The pending-queue entry for an edit: kind/text/amount/occurredAt (the fields the rules allow
     * an update to change) plus the revision the write must land on. The caller adds updatedAt
     * (must be the server's time) before sending it.
     */
    public static Map<String, Object> updateOp(JSONObject log) {
        Map<String, Object> op = new HashMap<>();
        op.put("id", log.optString("id"));
        op.put("type", "update");
        op.put("kind", log.optString("kind"));
        op.put("text", log.optString("text"));
        op.put("amount", log.optString("amount"));
        op.put("occurredAt", log.optLong("occurredAt", 0));
        op.put("revision", revisionOf(log) + 1);
        return op;
    }

    /**
     * The pending-queue entry for a delete. The rules only allow deleting a document whose status
     * is already "deleting", so this is the first of two writes: flip the status, then (once that
     * succeeds) actually delete the document.
     */
    public static Map<String, Object> deleteOp(JSONObject log) {
        Map<String, Object> op = new HashMap<>();
        op.put("id", log.optString("id"));
        op.put("type", "delete");
        op.put("status", STATUS_DELETING);
        op.put("revision", revisionOf(log) + 1);
        return op;
    }

    /** The fields a queued op actually writes to Firestore: everything except the queue's own bookkeeping. */
    public static Map<String, Object> firestoreFields(Map<String, Object> op) {
        Map<String, Object> fields = new HashMap<>(op);
        fields.remove("id");
        fields.remove("type");
        return fields;
    }

    /**
     * The 10.1 restore rule: a downloaded log only overwrites what's on this phone when nothing
     * local is still waiting to be sent for it, and the cloud's revision is strictly newer. Equal
     * or older revisions mean this phone already has (at least) that version.
     */
    public static boolean cloudShouldReplaceLocal(boolean hasPendingOp, long localRevision, long cloudRevision) {
        return !hasPendingOp && cloudRevision > localRevision;
    }

    /** Whether a careLogs document is on its way out: some device set status to "deleting". */
    public static boolean cloudMarkedDeleting(String status) {
        return STATUS_DELETING.equals(status);
    }

    /**
     * Builds the local log for a careLogs document missing from this phone (made on another
     * device). Never sets audioFile: this phone never had the recording, so playback code must
     * treat a source "audio" log with no audioFile as recorded elsewhere. The caller fills in
     * backupUid (the account it came from) and the display "date" string.
     */
    public static JSONObject fromCloud(Map<String, Object> cloud) {
        try {
            JSONObject log = new JSONObject();
            log.put("id", str(cloud, "id"));
            log.put("petId", str(cloud, "petId"));
            log.put("pet", str(cloud, "petName"));
            log.put("kind", str(cloud, "kind"));
            log.put("text", str(cloud, "text"));
            log.put("source", str(cloud, "source"));
            log.put("amount", str(cloud, "amount"));
            log.put("transcript", str(cloud, "transcript"));
            log.put("occurredAt", num(cloud, "occurredAt"));
            log.put("durationMs", num(cloud, "durationMs"));
            log.put(REVISION_KEY, num(cloud, "revision"));
            return log;
        } catch (JSONException impossible) { throw new IllegalStateException(impossible); }
    }

    /** Mutates a local log to the cloud's state: the fields an update can change, plus its revision. */
    public static void applyCloud(JSONObject local, Map<String, Object> cloud) {
        try {
            local.put("kind", str(cloud, "kind"));
            local.put("text", str(cloud, "text"));
            local.put("amount", str(cloud, "amount"));
            local.put("occurredAt", num(cloud, "occurredAt"));
            local.put(REVISION_KEY, num(cloud, "revision"));
        } catch (JSONException impossible) { throw new IllegalStateException(impossible); }
    }

    private static String str(Map<String, Object> cloud, String key) {
        Object value = cloud.get(key);
        return value == null ? "" : value.toString();
    }

    private static long num(Map<String, Object> cloud, String key) {
        Object value = cloud.get(key);
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }
}

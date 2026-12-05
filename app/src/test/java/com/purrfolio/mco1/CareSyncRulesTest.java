package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;

public class CareSyncRulesTest {
    private static JSONObject syncedLog() throws Exception {
        return new JSONObject().put("id", "log-1").put("petId", "pet-1").put("pet", "Mochi")
                .put("kind", "Feeding").put("text", "1/2 cup kibble").put("source", "text")
                .put("amount", "1/2 cup").put("occurredAt", 1000L).put(CareSyncRules.REVISION_KEY, 1L);
    }

    @Test public void revisionOfDefaultsToZeroForAnUnsyncedOrMissingLog() throws Exception {
        assertEquals(0, CareSyncRules.revisionOf(null));
        assertEquals(0, CareSyncRules.revisionOf(new JSONObject().put("id", "x")));
        assertEquals(1, CareSyncRules.revisionOf(syncedLog()));
    }

    @Test public void isSyncedMatchesWhetherTheCloudHasACopy() throws Exception {
        assertFalse(CareSyncRules.isSynced(new JSONObject()));
        assertTrue(CareSyncRules.isSynced(syncedLog()));
    }

    @Test public void updateOpCarriesTheFourEditableFieldsAndTheNextRevision() throws Exception {
        JSONObject log = syncedLog().put("kind", "Medication").put("text", "half a pill").put("amount", "half a pill").put("occurredAt", 2000L);
        Map<String, Object> op = CareSyncRules.updateOp(log);
        assertEquals("log-1", op.get("id"));
        assertEquals("update", op.get("type"));
        assertEquals("Medication", op.get("kind"));
        assertEquals("half a pill", op.get("text"));
        assertEquals("half a pill", op.get("amount"));
        assertEquals(2000L, op.get("occurredAt"));
        assertEquals(2L, op.get("revision")); // was revision 1, this edit targets 2
    }

    @Test public void deleteOpTargetsTheDeletingStatusAndTheNextRevision() throws Exception {
        Map<String, Object> op = CareSyncRules.deleteOp(syncedLog());
        assertEquals("log-1", op.get("id"));
        assertEquals("delete", op.get("type"));
        assertEquals("deleting", op.get("status"));
        assertEquals(2L, op.get("revision"));
    }

    @Test public void repeatedEditsBeforeAnySyncKeepBumpingFromTheConfirmedRevision() throws Exception {
        // The queue always targets confirmed+1 until a write actually lands; CareBackup overwrites
        // the queued op rather than stacking several, so this is the value it keeps recomputing.
        JSONObject log = syncedLog(); // revision 1, confirmed
        assertEquals(2L, CareSyncRules.updateOp(log).get("revision"));
        assertEquals(2L, CareSyncRules.updateOp(log).get("revision"));
    }

    @Test public void firestoreFieldsStripsQueueBookkeepingButKeepsTheRest() throws Exception {
        Map<String, Object> op = CareSyncRules.updateOp(syncedLog());
        Map<String, Object> fields = CareSyncRules.firestoreFields(op);
        assertFalse(fields.containsKey("id"));
        assertFalse(fields.containsKey("type"));
        assertEquals(5, fields.size()); // kind, text, amount, occurredAt, revision
        assertEquals(op.get("kind"), fields.get("kind"));
        assertEquals(op.get("revision"), fields.get("revision"));
    }

    @Test public void firestoreFieldsOnADeleteOpIsJustStatusAndRevision() throws Exception {
        Map<String, Object> fields = CareSyncRules.firestoreFields(CareSyncRules.deleteOp(syncedLog()));
        assertEquals(2, fields.size());
        assertEquals("deleting", fields.get("status"));
        assertEquals(2L, fields.get("revision"));
    }

    @Test public void cloudShouldReplaceLocalOnlyWhenNothingIsPendingAndTheCloudIsNewer() {
        assertTrue(CareSyncRules.cloudShouldReplaceLocal(false, 1, 2));
        assertFalse(CareSyncRules.cloudShouldReplaceLocal(false, 2, 2)); // equal: local already has it
        assertFalse(CareSyncRules.cloudShouldReplaceLocal(false, 3, 2)); // local is somehow newer: keep it
        assertFalse(CareSyncRules.cloudShouldReplaceLocal(true, 1, 2)); // a local change hasn't been sent yet
    }

    @Test public void cloudMarkedDeletingOnlyMatchesTheDeletingStatus() {
        assertTrue(CareSyncRules.cloudMarkedDeleting("deleting"));
        assertFalse(CareSyncRules.cloudMarkedDeleting("ready"));
        assertFalse(CareSyncRules.cloudMarkedDeleting(null));
    }

    private static Map<String, Object> cloudDoc() {
        Map<String, Object> cloud = new HashMap<>();
        cloud.put("id", "log-9"); cloud.put("petId", "pet-1"); cloud.put("petName", "Bailey");
        cloud.put("kind", "Water"); cloud.put("text", "Topped up the bowl"); cloud.put("source", "text");
        cloud.put("amount", "2 cups"); cloud.put("transcript", ""); cloud.put("occurredAt", 5000L);
        cloud.put("durationMs", 0L); cloud.put("status", "ready"); cloud.put("revision", 3L);
        return cloud;
    }

    @Test public void fromCloudBuildsALocalLogWithNoAudioFileOrDate() {
        JSONObject local = CareSyncRules.fromCloud(cloudDoc());
        assertEquals("log-9", local.optString("id"));
        assertEquals("pet-1", local.optString("petId"));
        assertEquals("Bailey", local.optString("pet"));
        assertEquals("Water", local.optString("kind"));
        assertEquals("Topped up the bowl", local.optString("text"));
        assertEquals("text", local.optString("source"));
        assertEquals("2 cups", local.optString("amount"));
        assertEquals(5000L, local.optLong("occurredAt"));
        assertEquals(3L, CareSyncRules.revisionOf(local));
        assertFalse(local.has("audioFile"));
        assertFalse(local.has("date"));
        assertFalse(local.has(CareBackupRules.UPLOADED_TO));
    }

    @Test public void fromCloudForAnAudioLogStillHasNoAudioFile() {
        Map<String, Object> cloud = cloudDoc();
        cloud.put("source", "audio"); cloud.put("kind", "Observation"); cloud.put("durationMs", 4000L);
        JSONObject local = CareSyncRules.fromCloud(cloud);
        assertEquals("audio", local.optString("source"));
        assertEquals(4000L, local.optLong("durationMs"));
        assertFalse(local.has("audioFile")); // this phone never had the recording
    }

    @Test public void applyCloudOverwritesOnlyTheEditableFieldsAndRevision() throws Exception {
        JSONObject local = syncedLog().put("petId", "pet-1").put("pet", "Mochi").put("source", "text");
        Map<String, Object> cloud = cloudDoc();
        cloud.put("id", "log-1"); // same log, edited elsewhere
        CareSyncRules.applyCloud(local, cloud);
        assertEquals("Water", local.optString("kind"));
        assertEquals("Topped up the bowl", local.optString("text"));
        assertEquals("2 cups", local.optString("amount"));
        assertEquals(5000L, local.optLong("occurredAt"));
        assertEquals(3L, CareSyncRules.revisionOf(local));
        // untouched: identity/pet fields an update can never change
        assertEquals("pet-1", local.optString("petId"));
        assertEquals("Mochi", local.optString("pet"));
        assertEquals("text", local.optString("source"));
    }
}

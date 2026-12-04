package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;

public class CareBackupRulesTest {
    private static final long NOW = 1_800_000_000_000L;

    private static JSONObject log() throws Exception {
        return new JSONObject().put("id", "log-1").put("petId", "pet-1").put("pet", "Mochi")
                .put("kind", "Feeding").put("text", "1/2 cup kibble").put("source", "text").put("occurredAt", NOW - 1000);
    }

    @Test public void textLogBecomesACareLogsDocument() throws Exception {
        CareBackupRules.Result r = CareBackupRules.toCloud(log(), null, "device-1", NOW);
        assertTrue(r.ok());
        Map<String, Object> f = r.fields;
        assertEquals(13, f.size()); // + createdAt and updatedAt from the server = the 15 fields the rules require
        assertEquals("log-1", f.get("id"));
        assertEquals("pet-1", f.get("petId"));
        assertEquals("Mochi", f.get("petName"));
        assertEquals("Feeding", f.get("kind"));
        assertEquals("text", f.get("source"));
        assertEquals("", f.get("amount"));
        assertEquals("", f.get("transcript"));
        assertEquals(NOW - 1000, f.get("occurredAt"));
        assertEquals(0L, f.get("durationMs"));
        assertEquals("", f.get("audioDeviceId"));
        assertEquals("ready", f.get("status"));
        assertEquals(1L, f.get("revision"));
    }

    @Test public void missingSourceIsTextAndMissingNameUsesThePet() throws Exception {
        JSONObject old = log();
        old.remove("source");
        old.remove("pet");
        CareBackupRules.Result r = CareBackupRules.toCloud(old, " Bailey ", "device-1", NOW);
        assertTrue(r.ok());
        assertEquals("text", r.fields.get("source"));
        assertEquals("Bailey", r.fields.get("petName"));
    }

    @Test public void voiceLogNeedsTranscriptAndAmountForFeeding() throws Exception {
        JSONObject voice = log().put("source", "voice").put("transcript", "Fed Mochi one cup at 7:30");
        assertEquals("This voice log has no amount.", CareBackupRules.toCloud(voice, null, "d", NOW).problem);
        voice.put("amount", "1 cup");
        assertTrue(CareBackupRules.toCloud(voice, null, "d", NOW).ok());
        voice.put("transcript", "");
        assertEquals("This voice log has no transcript.", CareBackupRules.toCloud(voice, null, "d", NOW).problem);
        JSONObject play = log().put("kind", "Playtime").put("source", "voice").put("transcript", "Played fetch");
        assertTrue(CareBackupRules.toCloud(play, null, "d", NOW).ok());
    }

    @Test public void audioNeedsObservationDurationAndDevice() throws Exception {
        JSONObject audio = log().put("kind", "Observation").put("source", "audio").put("durationMs", 5000L);
        CareBackupRules.Result r = CareBackupRules.toCloud(audio, null, "device-1", NOW);
        assertTrue(r.ok());
        assertEquals(5000L, r.fields.get("durationMs"));
        assertEquals("device-1", r.fields.get("audioDeviceId"));
        assertFalse(CareBackupRules.toCloud(audio.put("durationMs", 500L), null, "device-1", NOW).ok());
        assertFalse(CareBackupRules.toCloud(audio.put("durationMs", 61000L), null, "device-1", NOW).ok());
        assertFalse(CareBackupRules.toCloud(audio.put("durationMs", 5000L), null, "bad id!", NOW).ok());
        assertFalse(CareBackupRules.toCloud(audio.put("kind", "Feeding"), null, "device-1", NOW).ok());
    }

    @Test public void badLogsGiveAReason() throws Exception {
        assertEquals("This care log has no time saved.", CareBackupRules.toCloud(log().put("occurredAt", 0), null, "d", NOW).problem);
        assertEquals("This care log's time is in the future.",
                CareBackupRules.toCloud(log().put("occurredAt", NOW + 2L * 24 * 60 * 60 * 1000), null, "d", NOW).problem);
        assertFalse(CareBackupRules.toCloud(log().put("kind", "Bath"), null, "d", NOW).ok());
        assertFalse(CareBackupRules.toCloud(log().put("text", "  "), null, "d", NOW).ok());
        assertFalse(CareBackupRules.toCloud(log().put("petId", ""), null, "d", NOW).ok());
        assertFalse(CareBackupRules.toCloud(log().put("id", "has space"), null, "d", NOW).ok());
        assertFalse(CareBackupRules.toCloud(log().put("pet", ""), "", "d", NOW).ok());
        assertNull(CareBackupRules.toCloud(null, null, "d", NOW).fields);
    }

    @Test public void longTextIsCutToTheRuleLimits() throws Exception {
        String longText = new String(new char[5000]).replace('\0', 'a');
        CareBackupRules.Result r = CareBackupRules.toCloud(log().put("text", longText).put("pet", longText), null, "d", NOW);
        assertEquals(4000, ((String) r.fields.get("text")).length());
        assertEquals(120, ((String) r.fields.get("petName")).length());
    }

    @Test public void pendingCountsIgnoreUploadedAndSkipped() throws Exception {
        JSONObject fresh = log();
        JSONObject uploaded = log().put(CareBackupRules.UPLOADED_TO, "uid-1");
        JSONObject skipped = log().put(CareBackupRules.SKIPPED, "No time");
        assertTrue(CareBackupRules.isPending(fresh));
        assertFalse(CareBackupRules.isPending(uploaded));
        assertFalse(CareBackupRules.isPending(skipped));
        assertEquals(1, CareBackupRules.pendingCount(Arrays.asList(fresh, uploaded, skipped)));
        assertEquals(1, CareBackupRules.skippedCount(Arrays.asList(fresh, uploaded, skipped)));
        assertEquals(0, CareBackupRules.pendingCount(null));
    }
}

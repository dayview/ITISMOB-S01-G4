package com.purrfolio.mco1;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * 11.2 Care Circle Activity Log: plain Java rules for the entries saved in pets/{petId}/activity
 * (see CareWrites.activity). No Android or Firebase types, so ActivityLogTest runs on the JVM.
 */
public final class ActivityLog {
    private ActivityLog() { }

    public static final String ALL = "All Activities";
    public static final String CARE_LOGS = "Care Logs";
    public static final String DOCUMENTS = "Documents";
    public static final String REMINDERS = "Reminders";
    public static final String PROFILE = "Profile";
    public static final String CARE_CIRCLE = "Care Circle";
    public static final String OTHER = "Other";
    /** The filter choices on the screen, in order. */
    public static final List<String> FILTERS = Collections.unmodifiableList(
            Arrays.asList(ALL, CARE_LOGS, DOCUMENTS, REMINDERS, PROFILE, CARE_CIRCLE));

    /** One saved action: who did what, and when. */
    public static final class Entry {
        public final String id, action, detail, authorId, authorName;
        public final long timestamp;

        public Entry(String id, String action, String detail, String authorId, String authorName, long timestamp) {
            this.id = clean(id);
            this.action = clean(action).isEmpty() ? "Activity" : clean(action);
            this.detail = clean(detail);
            this.authorId = clean(authorId);
            this.authorName = clean(authorName).isEmpty() ? "Someone" : clean(authorName);
            this.timestamp = timestamp;
        }

        public String category() { return categoryOf(action); }

        /** "You" for the signed-in user, otherwise the saved name. */
        public String by(String viewerId) {
            return !authorId.isEmpty() && authorId.equals(viewerId) ? "You" : authorName;
        }
    }

    /** Reads one Firestore document's fields. Missing or wrong-typed fields give safe defaults instead of a crash. */
    public static Entry fromMap(String id, Map<String, Object> data) {
        if (data == null) return new Entry(id, "", "", "", "", 0);
        Object time = data.get("timestamp");
        return new Entry(id, string(data.get("action")), string(data.get("detail")), string(data.get("authorId")),
                string(data.get("authorName")), time instanceof Number ? ((Number) time).longValue() : 0);
    }

    /** Which filter an action belongs under, from the action names CareWrites.activity is called with. */
    public static String categoryOf(String action) {
        String a = action == null ? "" : action.toLowerCase(Locale.ROOT);
        if (a.contains("care log") || a.startsWith("logged")) return CARE_LOGS;
        if (a.contains("document")) return DOCUMENTS;
        if (a.contains("reminder")) return REMINDERS;
        if (a.contains("pet profile")) return PROFILE;
        if (a.contains("caregiver") || a.contains("access") || a.contains("sharing") || a.contains("care circle")) {
            return CARE_CIRCLE;
        }
        return OTHER;
    }

    /** Icon name (as drawn by PhaseTwoScreens.icon) for a category. */
    public static String iconFor(String category) {
        switch (category) {
            case CARE_LOGS: return "Care";
            case DOCUMENTS: return "Document";
            case REMINDERS: return "Bell";
            case PROFILE: return "Edit";
            case CARE_CIRCLE: return "Pets";
            default: return "Notes";
        }
    }

    /** Newest first, keeping only the chosen filter. ALL (or null) keeps everything. */
    public static List<Entry> filter(List<Entry> entries, String filter) {
        List<Entry> out = new ArrayList<>();
        if (entries == null) return out;
        for (Entry e : entries) if (filter == null || ALL.equals(filter) || e.category().equals(filter)) out.add(e);
        Collections.sort(out, (x, y) -> Long.compare(y.timestamp, x.timestamp));
        return out;
    }

    /**
     * Splits newest-first entries into days, keyed by a heading such as "Today · Fri, Dec 4, 2026",
     * "Yesterday · Thu, Dec 3, 2026" or "Mon, Nov 30, 2026". The time and zone are passed in for tests.
     */
    public static Map<String, List<Entry>> byDay(List<Entry> newestFirst, long nowMillis, TimeZone zone) {
        Map<String, List<Entry>> days = new LinkedHashMap<>();
        for (Entry e : newestFirst) {
            String heading = dayHeading(e.timestamp, nowMillis, zone);
            List<Entry> day = days.get(heading);
            if (day == null) { day = new ArrayList<>(); days.put(heading, day); }
            day.add(e);
        }
        return days;
    }

    public static String dayHeading(long timestamp, long nowMillis, TimeZone zone) {
        SimpleDateFormat date = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.US);
        date.setTimeZone(zone);
        String label = date.format(new Date(timestamp));
        long days = dayNumber(nowMillis, zone) - dayNumber(timestamp, zone);
        if (days == 0) return "Today · " + label;
        if (days == 1) return "Yesterday · " + label;
        return label;
    }

    /** "8:05 AM" */
    public static String timeLabel(long timestamp, TimeZone zone) {
        SimpleDateFormat time = new SimpleDateFormat("h:mm a", Locale.US);
        time.setTimeZone(zone);
        return time.format(new Date(timestamp));
    }

    /** Days since the epoch in this zone, so midnight is where the day changes. */
    private static long dayNumber(long millis, TimeZone zone) {
        Calendar c = Calendar.getInstance(zone, Locale.US);
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return Math.floorDiv(c.getTimeInMillis() + zone.getOffset(c.getTimeInMillis()), 24L * 60 * 60 * 1000);
    }

    private static String string(Object value) { return value instanceof String ? (String) value : ""; }
    private static String clean(String value) { return value == null ? "" : value.trim(); }
}

package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import org.junit.Test;

public class ActivityLogTest {
    private static final TimeZone MANILA = TimeZone.getTimeZone("Asia/Manila");

    private static long at(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance(MANILA);
        c.clear();
        c.set(year, month - 1, day, hour, minute);
        return c.getTimeInMillis();
    }

    private static ActivityLog.Entry entry(String id, String action, long time) {
        return new ActivityLog.Entry(id, action, "", "uid-" + id, "Name " + id, time);
    }

    @Test public void categoriesMatchTheActionsTheAppWrites() {
        assertEquals(ActivityLog.CARE_CIRCLE, ActivityLog.categoryOf("Started sharing"));
        assertEquals(ActivityLog.CARE_CIRCLE, ActivityLog.categoryOf("Added caregiver"));
        assertEquals(ActivityLog.CARE_CIRCLE, ActivityLog.categoryOf("Granted access"));
        assertEquals(ActivityLog.CARE_CIRCLE, ActivityLog.categoryOf("Removed access"));
        assertEquals(ActivityLog.CARE_CIRCLE, ActivityLog.categoryOf("Removed caregiver"));
        assertEquals(ActivityLog.CARE_CIRCLE, ActivityLog.categoryOf("Left care circle"));
        assertEquals(ActivityLog.REMINDERS, ActivityLog.categoryOf("Added reminder"));
        assertEquals(ActivityLog.REMINDERS, ActivityLog.categoryOf("Completed reminder"));
        assertEquals(ActivityLog.CARE_LOGS, ActivityLog.categoryOf("Logged Feeding"));
        assertEquals(ActivityLog.CARE_LOGS, ActivityLog.categoryOf("Edited care log"));
        assertEquals(ActivityLog.CARE_LOGS, ActivityLog.categoryOf("Deleted care log"));
        assertEquals(ActivityLog.DOCUMENTS, ActivityLog.categoryOf("Added document"));
        assertEquals(ActivityLog.PROFILE, ActivityLog.categoryOf("Edited pet profile"));
        assertEquals(ActivityLog.OTHER, ActivityLog.categoryOf("Something new"));
        assertEquals(ActivityLog.OTHER, ActivityLog.categoryOf(null));
    }

    @Test public void fromMapReadsFieldsAndSurvivesBadData() {
        Map<String, Object> data = new HashMap<>();
        data.put("action", "Added caregiver");
        data.put("detail", "Pao Sitter · Sitter");
        data.put("authorId", "u1");
        data.put("authorName", "Paolo");
        data.put("timestamp", 1234L);
        ActivityLog.Entry e = ActivityLog.fromMap("doc1", data);
        assertEquals("doc1", e.id);
        assertEquals("Added caregiver", e.action);
        assertEquals("Pao Sitter · Sitter", e.detail);
        assertEquals("Paolo", e.authorName);
        assertEquals(1234L, e.timestamp);

        Map<String, Object> broken = new HashMap<>();
        broken.put("timestamp", "yesterday");
        broken.put("authorName", 7);
        ActivityLog.Entry b = ActivityLog.fromMap("doc2", broken);
        assertEquals("Activity", b.action);
        assertEquals("Someone", b.authorName);
        assertEquals(0L, b.timestamp);
        assertEquals("Activity", ActivityLog.fromMap("doc3", null).action);
    }

    @Test public void byShowsYouForTheViewer() {
        ActivityLog.Entry e = new ActivityLog.Entry("1", "Added reminder", "", "me", "Paolo", 0);
        assertEquals("You", e.by("me"));
        assertEquals("Paolo", e.by("someone-else"));
        assertEquals("Someone", new ActivityLog.Entry("2", "x", "", "", "", 0).by(""));
    }

    @Test public void filterKeepsOneCategoryNewestFirst() {
        List<ActivityLog.Entry> all = Arrays.asList(
                entry("a", "Added reminder", 100), entry("b", "Added caregiver", 300), entry("c", "Completed reminder", 200));
        List<ActivityLog.Entry> reminders = ActivityLog.filter(all, ActivityLog.REMINDERS);
        assertEquals(2, reminders.size());
        assertEquals("c", reminders.get(0).id);
        assertEquals("a", reminders.get(1).id);
        assertEquals("b", ActivityLog.filter(all, ActivityLog.ALL).get(0).id);
        assertEquals(3, ActivityLog.filter(all, null).size());
        assertTrue(ActivityLog.filter(null, ActivityLog.ALL).isEmpty());
    }

    @Test public void daysAreTodayYesterdayThenDates() {
        long now = at(2026, 12, 4, 18, 30);
        assertEquals("Today · Fri, Dec 4, 2026", ActivityLog.dayHeading(at(2026, 12, 4, 0, 5), now, MANILA));
        assertEquals("Yesterday · Thu, Dec 3, 2026", ActivityLog.dayHeading(at(2026, 12, 3, 23, 59), now, MANILA));
        assertEquals("Mon, Nov 30, 2026", ActivityLog.dayHeading(at(2026, 11, 30, 9, 0), now, MANILA));
        assertEquals("8:05 AM", ActivityLog.timeLabel(at(2026, 12, 4, 8, 5), MANILA));
    }

    @Test public void byDayGroupsInOrder() {
        long now = at(2026, 12, 4, 18, 0);
        List<ActivityLog.Entry> newestFirst = new ArrayList<>(Arrays.asList(
                entry("a", "x", at(2026, 12, 4, 10, 0)), entry("b", "x", at(2026, 12, 4, 9, 0)),
                entry("c", "x", at(2026, 12, 3, 9, 0)), entry("d", "x", at(2026, 12, 1, 9, 0))));
        Map<String, List<ActivityLog.Entry>> days = ActivityLog.byDay(newestFirst, now, MANILA);
        List<String> headings = new ArrayList<>(days.keySet());
        assertEquals(Arrays.asList("Today · Fri, Dec 4, 2026", "Yesterday · Thu, Dec 3, 2026", "Tue, Dec 1, 2026"), headings);
        assertEquals(2, days.get(headings.get(0)).size());
    }
}

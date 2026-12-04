package com.purrfolio.mco1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses speech recognizer text into an editable care draft. */
public final class CareCapture {
    private CareCapture() {}

    public static final String FIELD_PET = "pet";
    public static final String FIELD_ACTIVITY = "activity";
    public static final String FIELD_AMOUNT = "amount";
    public static final String FIELD_TIME = "time";

    public static final class Draft {
        private final String pet, activity, amount, time, transcript;
        Draft(String pet, String activity, String amount, String time, String transcript) {
            this.pet = pet; this.activity = activity; this.amount = amount;
            this.time = time; this.transcript = transcript;
        }
        public String getPet() { return pet; }
        public String getActivity() { return activity; }
        public String getAmount() { return amount; }
        public String getTime() { return time; }
        public String getTranscript() { return transcript; }

        /** A copy with one field replaced, used to fold a follow-up answer into the draft. */
        public Draft withField(String field, String value) {
            switch (field) {
                case FIELD_PET: return new Draft(value, activity, amount, time, transcript);
                case FIELD_ACTIVITY: return new Draft(pet, value, amount, time, transcript);
                case FIELD_AMOUNT: return new Draft(pet, activity, value, time, transcript);
                case FIELD_TIME: return new Draft(pet, activity, amount, value, transcript);
                default: return this;
            }
        }
    }

    private static final LinkedHashMap<String, String> ACTIVITIES = new LinkedHashMap<>();
    private static final Pattern AMOUNT = Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(?:cups?|tablespoons?|teaspoons?|tbsp|tsp|ml|milliliters?|grams?|g|kg|pills?|tablets?|doses?|scoops?)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile("\\b(?:at\\s+)?(?:1[0-2]|0?[1-9]):[0-5]\\d\\s*(?:am|pm)?\\b|\\b(?:at\\s+)?(?:1[0-2]|0?[1-9])\\s*(?:am|pm)\\b", Pattern.CASE_INSENSITIVE);
    static {
        ACTIVITIES.put("fed", "Feeding"); ACTIVITIES.put("feed", "Feeding"); ACTIVITIES.put("feeding", "Feeding");
        ACTIVITIES.put("medication", "Medication"); ACTIVITIES.put("medicine", "Medication"); ACTIVITIES.put("gave medicine", "Medication");
        ACTIVITIES.put("vitamin", "Vitamins"); ACTIVITIES.put("water", "Water"); ACTIVITIES.put("groom", "Grooming");
        ACTIVITIES.put("walk", "Playtime"); ACTIVITIES.put("play", "Playtime"); ACTIVITIES.put("vet", "Vet Visit");
    }

    public static Draft parse(String transcript, List<String> petNames) {
        String pet = matchPet(transcript, petNames);
        String activity = matchActivity(transcript);
        String amount = match(AMOUNT, transcript);
        String time = match(TIME, transcript);
        if (time != null) time = time.replaceFirst("(?i)^at\\s+", "").trim();
        return new Draft(pet, activity, amount, time, transcript.trim());
    }

    /** Parses a single follow-up answer (e.g. "Mochi", "half a cup", "7:30 AM") into just that field. */
    public static String parseField(String field, String text, List<String> petNames) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;
        switch (field) {
            case FIELD_PET: return matchPet(trimmed, petNames);
            case FIELD_ACTIVITY: return matchActivity(trimmed);
            case FIELD_AMOUNT: {
                String amount = match(AMOUNT, trimmed);
                return amount != null ? amount : trimmed;
            }
            case FIELD_TIME: {
                String time = match(TIME, trimmed);
                return time != null ? time.replaceFirst("(?i)^at\\s+", "").trim() : null;
            }
            default: return null;
        }
    }

    /** Whether this activity needs an amount before it can be confirmed. */
    public static boolean needsAmount(String activity) {
        return "Feeding".equals(activity) || "Medication".equals(activity)
                || "Vitamins".equals(activity) || "Water".equals(activity);
    }

    /** The first field a conversational follow-up should ask about, or null if the draft is complete. */
    public static String firstMissingField(Draft draft) {
        if (draft.getPet() == null) return FIELD_PET;
        if (draft.getActivity() == null) return FIELD_ACTIVITY;
        if (needsAmount(draft.getActivity()) && draft.getAmount() == null) return FIELD_AMOUNT;
        if (draft.getTime() == null) return FIELD_TIME;
        return null;
    }

    /** The question to speak aloud for a missing field. */
    public static String questionFor(String field) {
        switch (field) {
            case FIELD_PET: return "Which pet?";
            case FIELD_ACTIVITY: return "What did you do?";
            case FIELD_AMOUNT: return "How much?";
            case FIELD_TIME: return "What time?";
            default: return "";
        }
    }

    private static String matchPet(String text, List<String> petNames) {
        String lower = text.toLowerCase(Locale.ROOT);
        List<String> sorted = new ArrayList<>(petNames);
        sorted.sort(Comparator.comparingInt(String::length).reversed());
        for (String name : sorted) {
            if (Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(name.toLowerCase(Locale.ROOT)) + "(?![\\p{L}\\p{N}])").matcher(lower).find()) {
                return name;
            }
        }
        return null;
    }

    private static String matchActivity(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : ACTIVITIES.entrySet()) {
            if (Pattern.compile("\\b" + Pattern.quote(entry.getKey()) + "\\w*\\b").matcher(lower).find()) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String match(Pattern pattern, String input) {
        Matcher matcher = pattern.matcher(input);
        return matcher.find() ? matcher.group().trim() : null;
    }
}

package com.purrfolio.mco1;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Small helpers for walking a screen's View tree in instrumented tests, the same way
 * CareCircleAccessibilityTest's findText/findRow do, without pulling in Espresso.
 */
final class ViewQuery {
    private ViewQuery() { }

    /** The first TextView whose text equals (or, if not exact, contains) this text. Null when there is none. */
    static View findText(View root, String text, boolean exact) {
        if (root instanceof TextView) {
            String shown = ((TextView) root).getText().toString();
            if (exact ? shown.equals(text) : shown.contains(text)) return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), text, exact);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The first view whose spoken description equals this text exactly. Null when there is none. */
    static View findByDescription(View root, String exactDescription) {
        CharSequence description = root.getContentDescription();
        if (description != null && description.toString().equals(exactDescription)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByDescription(group.getChildAt(i), exactDescription);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The first view whose spoken description starts with this text. Null when there is none. */
    static View findByDescriptionPrefix(View root, String prefix) {
        CharSequence description = root.getContentDescription();
        if (description != null && description.toString().startsWith(prefix)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByDescriptionPrefix(group.getChildAt(i), prefix);
                if (found != null) return found;
            }
        }
        return null;
    }
}

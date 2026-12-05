package com.example.qqmusicassistant;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.LinkedHashSet;
import java.util.Set;

/** Read-only observer for visible QQ Music UI text. No clicks or task submissions. */
public class TaskAssistService extends AccessibilityService {
    private static final String PREF = "coin_assistant";
    private long lastScan = 0;
    private static final int MAX_NODES_PER_SCAN = 500;
    private static final int MAX_TEXT_CHARS = 6000;

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null
                || !"com.tencent.qqmusic".contentEquals(event.getPackageName())) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_VIEW_SCROLLED) return;
        long now = System.currentTimeMillis();
        if (now - lastScan < 1400) return;
        // Throttle every scan, including pages with no matching keywords, so a busy
        // content-change stream cannot repeatedly traverse the accessibility tree.
        lastScan = now;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        if (root.getPackageName() == null || !"com.tencent.qqmusic".contentEquals(root.getPackageName())) {
            root.recycle();
            return;
        }
        StringBuilder visible = new StringBuilder();
        int[] visitedNodes = {0};
        try {
            collectText(root, visible, 0, visitedNodes);
        } finally {
            root.recycle();
        }
        String all = visible.toString();
        Set<String> hits = new LinkedHashSet<>();
        addIfContains(hits, all, "金币", "金币/奖励");
        addIfContains(hits, all, "任务", "任务中心");
        addIfContains(hits, all, "签到", "签到任务");
        addIfContains(hits, all, "听歌", "听歌任务");
        addIfContains(hits, all, "活动", "活动任务");
        if (hits.isEmpty()) return;

        StringBuilder result = new StringBuilder();
        for (String hit : hits) {
            if (result.length() > 0) result.append("、");
            result.append(hit);
        }
        android.content.SharedPreferences prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        String categories = result.toString();
        String previous = prefs.getString("last_match", "");
        android.content.SharedPreferences.Editor editor = prefs.edit()
                .putString("last_match", categories)
                .putLong("last_match_time", now)
                .putInt("last_match_count", hits.size())
                .putBoolean("recognition_seen", true);
        // Add a history item only when the recognized category set changes.
        if (!categories.equals(previous)) {
            String oldHistory = prefs.getString("recognition_history", "");
            String item = now + "|" + categories;
            String[] oldItems = oldHistory.isEmpty() ? new String[0] : oldHistory.split("\\n");
            StringBuilder history = new StringBuilder(item);
            int kept = 1;
            for (String old : oldItems) {
                if (kept >= 10) break;
                if (!old.isEmpty()) { history.append("\n").append(old); kept++; }
            }
            editor.putString("recognition_history", history.toString());
        }
        editor.apply();
    }

    private void addIfContains(Set<String> hits, String text, String keyword, String label) {
        if (text.contains(keyword)) hits.add(label);
    }

    private void collectText(AccessibilityNodeInfo node, StringBuilder out, int depth, int[] visitedNodes) {
        if (node == null || depth > 18 || out.length() >= MAX_TEXT_CHARS
                || visitedNodes[0] >= MAX_NODES_PER_SCAN) return;
        visitedNodes[0]++;
        CharSequence text = node.getText();
        appendBounded(out, text);
        CharSequence description = node.getContentDescription();
        appendBounded(out, description);
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try { collectText(child, out, depth + 1, visitedNodes); }
                finally { child.recycle(); }
            }
            if (visitedNodes[0] >= MAX_NODES_PER_SCAN || out.length() >= MAX_TEXT_CHARS) break;
        }
    }

    private void appendBounded(StringBuilder out, CharSequence value) {
        if (value == null || out.length() >= MAX_TEXT_CHARS) return;
        int remaining = MAX_TEXT_CHARS - out.length();
        int count = Math.min(value.length(), remaining);
        out.append(value, 0, count);
        if (out.length() < MAX_TEXT_CHARS) out.append(' ');
    }

    @Override public void onInterrupt() { }
}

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
        addIfContains(hits, all, "金币任务", "金币任务");
        addIfContains(hits, all, "奖励中心", "奖励中心");
        addIfContains(hits, all, "任务", "任务中心");
        addIfContains(hits, all, "任务进度", "任务进度");
        addIfContains(hits, all, "签到", "签到任务");
        addIfContains(hits, all, "连续签到", "连续签到");
        addIfContains(hits, all, "听歌", "听歌任务");
        addIfContains(hits, all, "累计听歌", "累计听歌");
        addIfContains(hits, all, "有效播放", "有效播放");
        addIfContains(hits, all, "活动", "活动任务");
        StringBuilder result = new StringBuilder();
        for (String hit : hits) {
            if (result.length() > 0) result.append("、");
            result.append(hit);
        }
        String categories = hits.isEmpty() ? "未识别到金币任务关键词" : result.toString();
        String taskStatus = detectTaskStatus(all);
        android.content.SharedPreferences prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        String previous = prefs.getString("last_match", "");
        android.content.SharedPreferences.Editor editor = prefs.edit()
                .putString("last_match", categories)
                .putString("last_task_status", taskStatus)
                .putLong("last_match_time", now)
                .putLong("last_task_time", now)
                .putInt("last_match_count", hits.size())
                .putBoolean("recognition_seen", true);
        if (!hits.isEmpty() && !categories.equals(previous)) {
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

    private String detectTaskStatus(String text) {
        boolean claim = text.contains("立即领取") || text.contains("领取奖励")
                || text.contains("领取金币") || text.contains("去领取");
        boolean todo = text.contains("去完成") || text.contains("立即参与")
                || text.contains("待完成") || text.contains("未完成")
                || text.contains("未达成") || text.contains("开始任务");
        boolean done = text.contains("已完成") || text.contains("已领取")
                || text.contains("已签到") || text.contains("任务完成")
                || text.contains("已达成") || text.contains("领取成功");
        boolean ongoing = text.contains("进行中") || text.contains("正在进行")
                || text.contains("任务进行中");

        StringBuilder hints = new StringBuilder();
        if (text.contains("签到")) hints.append("签到任务、");
        if (text.contains("听歌")) hints.append("听歌任务、");
        if (text.contains("浏览")) hints.append("浏览任务、");
        if (text.contains("金币")) hints.append("金币奖励、");
        if (text.contains("活动")) hints.append("活动任务、");
        if (text.contains("奖励中心")) hints.append("奖励中心、");
        if (text.contains("任务进度")) hints.append("任务进度、");
        if (hints.length() > 0) hints.setLength(hints.length() - 1);

        String status;
        if (claim) status = "出现领取提示，请核对条件后自行领取";
        else if (todo) status = "发现待完成或未达成提示，请查看任务要求";
        else if (done) status = "出现已完成提示，请核对实际状态";
        else if (ongoing) status = "任务可能正在进行，请查看当前进度";
        else status = "暂未发现明确的任务状态";

        if (hints.length() > 0) return status + "；识别类别：" + hints;
        return status;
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

package com.example.qqmusicassistant;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;
import android.text.InputType;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREF = "coin_assistant";
    private static final String[] TASKS = {"每日签到", "听歌任务", "浏览活动", "其他金币任务"};
    private static final String[] COIN_SOURCES = {"每日签到", "听歌任务", "活动任务", "其他/历史未分类"};
    private SharedPreferences prefs;
    private TextView progress, recognition, dayLabel, history, coinSummary, coinHistory, coinTrend, recognitionHistory, reminderStatus, accessibilityStatus;
    private TextView assistAdvice;
    private CoinChartView coinChart;
    private int chartRange = 7;
    private TextView coinChartTitle;
    private TextView coinChartSummary;
    private TextView[] chartRangeButtons = new TextView[3];
    private CheckBox[] checks = new CheckBox[TASKS.length];
    private LinearLayout taskList;
    private String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date()); }
    private SharedPreferences themePrefs() { return getSharedPreferences(PREF + "_ui", MODE_PRIVATE); }
    private boolean isDarkTheme() { return themePrefs().getBoolean("dark_theme", false); }
    private int primaryTextColor() { return isDarkTheme() ? Color.rgb(245, 247, 255) : Color.rgb(35, 48, 70); }
    private int secondaryTextColor() { return isDarkTheme() ? Color.rgb(202, 211, 235) : Color.rgb(75, 90, 110); }
    private int mutedTextColor() { return isDarkTheme() ? Color.rgb(177, 190, 220) : Color.rgb(105, 116, 130); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        ensureToday();
        if (prefs.getBoolean("daily_reminder_enabled", false)) ReminderReceiver.scheduleNext(this);
        buildUi();
    }
    @Override protected void onResume() { super.onResume(); if (prefs != null) refresh(); }

    private void ensureToday() {
        String d = today();
        if (!d.equals(prefs.getString("date", ""))) {
            // Keep dated records so the user can review the previous seven days.
            prefs.edit().putString("date", d).apply();
        }
    }
    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(26),dp(20),dp(22));
        boolean darkTheme = isDarkTheme();
        GradientDrawable pageBackground = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                darkTheme
                        ? new int[]{Color.rgb(7, 12, 32), Color.rgb(25, 24, 66), Color.rgb(8, 48, 68)}
                        : new int[]{Color.rgb(20, 35, 86), Color.rgb(65, 55, 145), Color.rgb(20, 126, 153)});
        root.setBackground(pageBackground);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
        }
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            getWindow().getDecorView().setSystemUiVisibility(darkTheme ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        // Android 15 enforces edge-to-edge for apps targeting API 35. Apply system-bar
        // insets to the scrolling content so controls remain visible and tappable.
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                view.setPadding(dp(20) + bars.left, dp(26) + bars.top,
                        dp(20) + bars.right, dp(22) + bars.bottom);
                return insets;
            });
        }
        LinearLayout hero = panel();
        hero.setPadding(dp(20), dp(19), dp(20), dp(18));
        TextView title = new TextView(this);
        title.setText("♫  QQ音乐金币助手");
        title.setTextSize(24);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.WHITE);
        hero.addView(title);
        TextView sub = new TextView(this);
        sub.setText("V2.2.0  ·  自定义每日提醒时间");
        sub.setTextSize(13);
        sub.setTextColor(Color.rgb(232, 240, 255));
        sub.setPadding(0, dp(6), 0, 0);
        hero.addView(sub);
        root.addView(hero);
        addButton(root, "⚙ 应用设置", v -> showSettings());
        LinearLayout panel = panel();
        TextView h = text("今日任务进度",17,true); panel.addView(h);
        dayLabel = text(today(),12,false); dayLabel.setTextColor(mutedTextColor()); dayLabel.setPadding(0,dp(4),0,0); panel.addView(dayLabel);
        progress = text("已记录完成 0 / 4 项",15,true); progress.setTextColor((isDarkTheme() ? Color.rgb(119, 235, 190) : Color.rgb(22,130,105))); progress.setPadding(0,dp(10),0,dp(5)); panel.addView(progress);
        LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(-1, -2);
        summaryLp.topMargin = dp(14);
        root.addView(panel, summaryLp);

        LinearLayout coinPanel = panel();
        coinPanel.addView(text("金币收益统计",17,true));
        coinSummary = text("今日记录：0 金币\n近 7 天累计：0 金币",14,false);
        coinSummary.setTextColor((isDarkTheme() ? Color.rgb(255, 211, 125) : Color.rgb(190,125,20))); coinSummary.setPadding(0,dp(8),0,dp(4));
        coinPanel.addView(coinSummary);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1,-2); cp.topMargin=dp(12); root.addView(coinPanel,cp);

        LinearLayout coinHistoryPanel = panel();
coinHistoryPanel.addView(text("最近30天金币明细",15,true));
coinHistory = text("正在加载...",13,false);
coinHistory.setTextColor(secondaryTextColor());
coinHistory.setPadding(0,dp(8),0,0);
coinHistoryPanel.addView(coinHistory);
LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(-1,-2);
chp.topMargin=dp(12);
root.addView(coinHistoryPanel,chp);
LinearLayout trendPanel = panel();
        coinChartTitle = text("近7天金币趋势",16,true);
        trendPanel.addView(coinChartTitle);
        coinTrend = text("正在计算趋势…",13,false);
        coinTrend.setTextColor(secondaryTextColor());
        coinTrend.setPadding(0,dp(8),0,0);
        trendPanel.addView(coinTrend);

        LinearLayout rangeRow = new LinearLayout(this);
        rangeRow.setOrientation(LinearLayout.HORIZONTAL);
        rangeRow.setPadding(0,dp(12),0,0);
        String[] rangeNames = {"近7天", "近30天", "本月"};
        final int[] rangeValues = {7, 30, 0};
        for (int i = 0; i < rangeNames.length; i++) {
            final int selectedRange = rangeValues[i];
            TextView chip = text(rangeNames[i],12,true);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding(dp(8),dp(9),dp(8),dp(9));
            chartRangeButtons[i] = chip;
            LinearLayout.LayoutParams chipLp =
                new LinearLayout.LayoutParams(0,-2,1f);
            if (i < rangeNames.length - 1) chipLp.rightMargin = dp(8);
            rangeRow.addView(chip,chipLp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    setChartRange(selectedRange);
                }
            });
        }
        trendPanel.addView(rangeRow);
        updateChartRangeButtons();

        coinChart = new CoinChartView();
        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(-1, dp(190));
        chartLp.topMargin = dp(12);
        trendPanel.addView(coinChart, chartLp);
        coinChartSummary = text("",13,true);
        coinChartSummary.setTextColor(secondaryTextColor());
        coinChartSummary.setPadding(0,dp(10),0,dp(2));
        trendPanel.addView(coinChartSummary);
        updateChartSummary();
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(12); root.addView(trendPanel,tp);

        LinearLayout taskPanel = panel();
        TextView section = text("任务清单（完成后勾选）",17,true);
        section.setTextColor(primaryTextColor());
        section.setPadding(0, 0, 0, dp(8));
        taskPanel.addView(section);
        taskList = new LinearLayout(this);
        taskList.setOrientation(LinearLayout.VERTICAL);
        taskPanel.addView(taskList);
        LinearLayout.LayoutParams taskPanelLp = new LinearLayout.LayoutParams(-1, -2);
        taskPanelLp.topMargin = dp(14);
        root.addView(taskPanel, taskPanelLp);
        for (int i=0;i<TASKS.length;i++){
            String category = i==0 ? "每日任务" : i==1 ? "听歌任务" : i==2 ? "活动任务" : "其他任务";
            TextView categoryTitle = text(category,14,true);
            categoryTitle.setTextColor(secondaryTextColor());
            categoryTitle.setPadding(0,dp(i==0?4:12),0,dp(2));
            taskList.addView(categoryTitle);
            final int index=i;
            CheckBox cb = new CheckBox(this);
            cb.setText(TASKS[i]);
            cb.setTextSize(15);
            cb.setTextColor(primaryTextColor());
            cb.setPadding(dp(8),dp(8),dp(8),dp(8));
            cb.setOnCheckedChangeListener((button, checked)->{
                prefs.edit().putBoolean(taskKey(index,today()),checked).apply();
                updateProgress();
                updateHistory();
                updateTrend();
            });
            checks[i]=cb;
            taskList.addView(cb);
        }
        LinearLayout histPanel = panel();
        histPanel.addView(text("最近 7 天记录",15,true));
        history = text("暂无历史记录",13,false); history.setTextColor(mutedTextColor()); history.setPadding(0,dp(7),0,0); histPanel.addView(history);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1,-2); hp.topMargin=dp(12); root.addView(histPanel,hp);
        addButton(root,"记录今日金币",v -> recordCoins());
        addButton(root,"打开 QQ 音乐",v -> openMusic());

        addButton(root, "导出数据备份", v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "QQMusicCoinAssistant-backup.json");
            startActivityForResult(i, 7001);
        });
        addButton(root, "导入数据恢复", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            startActivityForResult(i, 7002);
        });
        addButton(root, "查看备份历史", v -> showBackupHistory());

        LinearLayout accessPanel = panel();
        accessPanel.addView(text("无障碍识别服务",15,true));
        accessibilityStatus = text("正在检查服务状态…",13,false);
        accessibilityStatus.setTextColor(mutedTextColor());
        accessibilityStatus.setPadding(0,dp(6),0,dp(4));
        accessPanel.addView(accessibilityStatus);
        LinearLayout.LayoutParams accessLp = new LinearLayout.LayoutParams(-1,-2); accessLp.topMargin=dp(12); root.addView(accessPanel,accessLp);
        addButton(root,"打开无障碍设置",v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        addButton(root,"刷新识别状态",v -> refresh());
        LinearLayout reminderPanel = panel();
        reminderPanel.addView(text("每日任务提醒",15,true));
        reminderStatus = text("提醒未开启",13,false);
        reminderStatus.setTextColor(mutedTextColor());
        reminderStatus.setPadding(0,dp(6),0,dp(4));
        reminderPanel.addView(reminderStatus);
        LinearLayout.LayoutParams reminderLp = new LinearLayout.LayoutParams(-1,-2); reminderLp.topMargin=dp(12); root.addView(reminderPanel,reminderLp);
        addButton(root,"设置每日提醒时间",v -> chooseReminderTime());
        addButton(root,"开启 / 关闭每日提醒",v -> toggleReminder());
        addButton(root,"清除最近识别记录",v -> { prefs.edit().remove("last_match").remove("last_match_time").remove("last_match_count").remove("last_task_status").remove("last_task_time").remove("recognition_history").putBoolean("recognition_seen",false).apply(); refresh(); Toast.makeText(this,"识别记录已清除",Toast.LENGTH_SHORT).show(); });
        addButton(root,"重置今日任务记录",v -> { SharedPreferences.Editor e=prefs.edit(); for(int i=0;i<TASKS.length;i++) e.putBoolean(taskKey(i,today()),false); e.apply(); refresh(); Toast.makeText(this,"今日记录已重置",Toast.LENGTH_SHORT).show(); });
        LinearLayout info = panel();
        TextView ih = text("页面识别状态",15,true); info.addView(ih);
        recognition = text("尚未识别到QQ音乐任务页面",13,false); recognition.setTextColor(mutedTextColor()); recognition.setPadding(0,dp(7),0,0); info.addView(recognition);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1,-2); ip.topMargin=dp(14); root.addView(info,ip);

        LinearLayout assistPanel = panel();
        assistPanel.addView(text("V2.2.0 任务操作辅助", 16, true));
        assistAdvice = text("等待识别任务页面…", 13, false);
        assistAdvice.setTextColor(mutedTextColor());
        assistAdvice.setPadding(0, dp(8), 0, dp(4));
        assistPanel.addView(assistAdvice);
        TextView assistHint = text(
                "操作流程：先刷新任务识别状态，再打开 QQ 音乐查看任务。"
                + "由你手动选择并操作任务，完成后返回助手刷新识别结果。",
                13, false);
        assistHint.setTextColor(mutedTextColor());
        assistHint.setPadding(0, dp(7), 0, dp(4));
        assistPanel.addView(assistHint);
        LinearLayout.LayoutParams assistLp =
                new LinearLayout.LayoutParams(-1, -2);
        assistLp.topMargin = dp(12);
        root.addView(assistPanel, assistLp);

        addButton(root, "打开 QQ 音乐", v -> {
            Intent launch = getPackageManager()
                    .getLaunchIntentForPackage("com.tencent.qqmusic");
            if (launch != null) {
                startActivity(launch);
            } else {
                Toast.makeText(this, "未找到 QQ 音乐，请先安装应用",
                        Toast.LENGTH_SHORT).show();
            }
        });

        LinearLayout recognitionPanel = panel();
        recognitionPanel.addView(text("最近识别历史（最多 10 条）",15,true));
        recognitionHistory = text("暂无识别历史",13,false);
        recognitionHistory.setTextColor(mutedTextColor());
        recognitionHistory.setPadding(0,dp(7),0,0);
        recognitionPanel.addView(recognitionHistory);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1,-2); rp.topMargin=dp(12); root.addView(recognitionPanel,rp);
        TextView note = text("说明：金币数量由你根据QQ音乐实际显示手动记录；任务完成状态也需按实际反馈手动勾选。无障碍服务仅读取QQ音乐可访问文字并分类显示关键词。本工具不自动点击、不循环播放、不伪造听歌记录，也不保证金币发放。",12,false);
        note.setTextColor(Color.rgb(232, 239, 255)); note.setLineSpacing(dp(3),1f); note.setPadding(dp(2),dp(16),dp(2),0); root.addView(note);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.addView(root); setContentView(scroll); refresh();
    }
    private void showSettings() {
        String[] options = {
                isDarkTheme() ? "切换到浅色主题" : "切换到深色主题",
                "设置每日提醒时间",
                prefs.getBoolean("daily_reminder_enabled", false) ? "关闭每日提醒" : "开启每日提醒",
                "打开无障碍设置",
                "关于应用"
        };
        new AlertDialog.Builder(this)
                .setTitle("应用设置")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            themePrefs().edit().putBoolean("dark_theme", !isDarkTheme()).apply();
                            recreate();
                            break;
                        case 1:
                            chooseReminderTime();
                            break;
                        case 2:
                            toggleReminder();
                            break;
                        case 3:
                            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                            break;
                        case 4:
                            new AlertDialog.Builder(this)
                                    .setTitle("关于 QQ音乐金币助手")
                                    .setMessage("用于手动记录金币和任务进度，提供数据备份、恢复、每日提醒及只读文字识别功能。")
                                    .setPositiveButton("确定", null)
                                    .show();
                            break;
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void refresh() {
        ensureToday();
        for(int i=0;i<TASKS.length;i++) checks[i].setChecked(prefs.getBoolean(taskKey(i, today()),false));
        updateProgress(); updateHistory(); updateCoins(); updateTrend(); updateReminderStatus(); updateAccessibilityStatus();
        String found=prefs.getString("last_match",""); long time=prefs.getLong("last_match_time",0);
        if(time>0) {
            int count = prefs.getInt("last_match_count", 0);
            String level = count <= 0 ? "未命中关键词" : count == 1 ? "单类关键词命中" : count == 2 ? "两类关键词命中" : "多类关键词命中";
            String taskStatus = prefs.getString("last_task_status", "尚无任务状态信息");
            recognition.setText("识别分类："+found+"\n识别强度："+level+"\n任务状态："+taskStatus+"\n最近检测："+new SimpleDateFormat("MM-dd HH:mm:ss",Locale.getDefault()).format(new Date(time))+"\n提示：文字识别仅提供线索，不代表任务已完成或金币已到账。");
            if (assistAdvice != null) assistAdvice.setText(buildTaskAdvice(found, taskStatus));
        }
        else {
            recognition.setText("尚未识别到任务关键词。请在QQ音乐中打开相关任务页面，保持页面可见后再刷新。");
            if (assistAdvice != null) assistAdvice.setText("暂未识别到任务。请打开QQ音乐任务页面，保持页面可见，再返回助手刷新。");
        }
        updateRecognitionHistory();
    }
    private String buildTaskAdvice(String found, String status) {
        StringBuilder advice = new StringBuilder();

        if (found.contains("签到")) {
            advice.append("• 每日签到：查看今天的签到状态。\n");
        }
        if (found.contains("听歌") || found.contains("有效播放")) {
            advice.append("• 听歌任务：查看任务要求和当前进度。\n");
        }
        if (found.contains("活动") || found.contains("浏览")) {
            advice.append("• 活动任务：查看活动规则和参与条件。\n");
        }
        if (found.contains("金币") || found.contains("奖励中心")) {
            advice.append("• 金币奖励：以QQ音乐页面实际显示为准。\n");
        }

        if (status.contains("领取提示")) {
            advice.append("• 当前状态：核对条件后由你手动领取。");
        } else if (status.contains("待完成") || status.contains("未达成")) {
            advice.append("• 当前状态：查看任务要求，由你决定是否继续。");
        } else if (status.contains("已完成")) {
            advice.append("• 当前状态：核对页面上的实际完成结果。");
        } else if (status.contains("进行")) {
            advice.append("• 当前状态：任务可能正在进行，请查看进度。");
        } else {
            advice.append("• 当前状态：暂时无法确定，请以QQ音乐页面为准。");
        }

        advice.append("\n所有操作均由你手动完成，助手只提供文字识别和提示。");
        return advice.toString();
    }

    private void updateRecognitionHistory() {
        if (recognitionHistory == null) return;
        String raw = prefs.getString("recognition_history", "");
        if (raw.isEmpty()) { recognitionHistory.setText("暂无识别历史"); return; }
        StringBuilder out = new StringBuilder();
        String[] items = raw.split("\\n");
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault());
        for (String item : items) {
            String[] parts = item.split("\\|", 2);
            if (parts.length != 2) continue;
            try {
                long time = Long.parseLong(parts[0]);
                if (out.length() > 0) out.append("\n");
                out.append(fmt.format(new Date(time))).append("  ·  ").append(parts[1]);
            } catch (NumberFormatException ignored) { }
        }
        recognitionHistory.setText(out.length() == 0 ? "暂无识别历史" : out.toString());
    }
    private String taskKey(int index, String date) { return "task_" + date + "_" + index; }
    private String coinKey(String date) { return "coins_" + date; }
    private void updateAccessibilityStatus() {
        if (accessibilityStatus == null) return;
        String expected = getPackageName() + "/" + TaskAssistService.class.getName();
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean active = false;
        if (enabled != null) {
            for (String component : enabled.split(":")) {
                if (expected.equalsIgnoreCase(component)) { active = true; break; }
            }
        }
        accessibilityStatus.setText(active
                ? "已开启：仅识别 QQ 音乐页面公开的无障碍文字，不会自动点击或播放。"
                : "尚未开启：点击下方按钮，在系统设置中启用识别服务。开启后返回本软件即可刷新状态。");
        accessibilityStatus.setTextColor(active
                ? (isDarkTheme() ? Color.rgb(119, 235, 190) : Color.rgb(22,130,105))
                : mutedTextColor());
    }
    private int reminderHour() { return prefs.getInt("reminder_hour", 10); }
    private int reminderMinute() { return prefs.getInt("reminder_minute", 0); }
    private String reminderTimeText() {
        return String.format(Locale.getDefault(), "%02d:%02d", reminderHour(), reminderMinute());
    }
    private void updateReminderStatus() {
        if (reminderStatus == null) return;
        boolean enabled = prefs.getBoolean("daily_reminder_enabled", false);
        reminderStatus.setText((enabled ? "已开启：每天 " : "提醒未开启，设定时间：每天 ")
                + reminderTimeText() + " 检查未完成任务并提醒");
    }
    private void chooseReminderTime() {
        new TimePickerDialog(this, (view, hour, minute) -> {
            prefs.edit().putInt("reminder_hour", hour)
                    .putInt("reminder_minute", minute).apply();
            if (prefs.getBoolean("daily_reminder_enabled", false))
                ReminderReceiver.scheduleNext(this);
            updateReminderStatus();
            Toast.makeText(this, "每日提醒时间已设为 " + reminderTimeText(),
                    Toast.LENGTH_SHORT).show();
        }, reminderHour(), reminderMinute(), true).show();
    }
    private void toggleReminder() {
        boolean enabled = prefs.getBoolean("daily_reminder_enabled", false);
        if (enabled) {
            prefs.edit().putBoolean("daily_reminder_enabled", false).apply();
            ReminderReceiver.cancel(this);
            updateReminderStatus();
            Toast.makeText(this, "每日提醒已关闭", Toast.LENGTH_SHORT).show();
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 701);
            return;
        }
        enableReminder();
    }
    private void enableReminder() {
        prefs.edit().putBoolean("daily_reminder_enabled", true).apply();
        ReminderReceiver.scheduleNext(this);
        updateReminderStatus();
        Toast.makeText(this, "每日 " + reminderTimeText() + " 提醒已开启", Toast.LENGTH_SHORT).show();
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 701) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) enableReminder();
            else Toast.makeText(this, "未获得通知权限，提醒无法显示", Toast.LENGTH_LONG).show();
        }
    }
    private void recordCoins() {
        new AlertDialog.Builder(this)
                .setTitle("选择金币来源")
                .setItems(COIN_SOURCES, (dialog, which) -> recordCoinsForSource(which))
                .setNegativeButton("取消", null)
                .show();
    }

    private void recordCoinsForSource(int source) {
        String date = today();
        ensureSourceMigration(date);

        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setHint("输入该来源今天获得的金币");
        int current = prefs.getInt(sourceKey(date, source), 0);
        if (current > 0) input.setText(String.valueOf(current));
        int pad = dp(20);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("记录：" + COIN_SOURCES[source])
                .setMessage("请按 QQ 音乐实际显示的数量填写。保存会更新该来源当天的记录。")
                .setView(input)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        Toast.makeText(this, "请输入金币数量", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        int amount = Integer.parseInt(value);
                        if (amount < 0 || amount > 10000000) throw new NumberFormatException();
                        prefs.edit().putInt(sourceKey(date, source), amount).apply();
                        updateCoins();
                        updateTrend();
                        Toast.makeText(this, "金币来源记录已保存", Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException ex) {
                        Toast.makeText(this, "请输入有效的非负整数", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private String sourceKey(String date, int source) {
        return "coins_source_" + date + "_" + source;
    }

    private void ensureSourceMigration(String date) {
        String marker = "coins_sources_initialized_" + date;
        if (prefs.getBoolean(marker, false)) return;

        int oldAmount = prefs.getInt(coinKey(date), 0);
        SharedPreferences.Editor editor = prefs.edit();
        if (oldAmount > 0) {
            editor.putInt(sourceKey(date, 3), oldAmount);
        }
        editor.putBoolean(marker, true).apply();
    }

    private int sourceCoinsOn(String date, int source) {
        ensureSourceMigration(date);
        return prefs.getInt(sourceKey(date, source), 0);
    }

    private int coinsOn(String date) {
        ensureSourceMigration(date);
        int total = 0;
        for (int i = 0; i < COIN_SOURCES.length; i++) {
            total += prefs.getInt(sourceKey(date, i), 0);
        }
        return total;
    }
    private void updateCoins() {
    if (coinSummary == null) return;
    java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
    java.util.Calendar c = java.util.Calendar.getInstance();
    int total7 = 0, total30 = 0, month = 0;
    int[] sourceMonth = new int[COIN_SOURCES.length];
    int year = c.get(java.util.Calendar.YEAR);
    int monthIndex = c.get(java.util.Calendar.MONTH);
    for (int d = 0; d < 30; d++) {
        String date = fmt.format(c.getTime());
        int amount = coinsOn(date);
        total30 += amount;
        if (d < 7) total7 += amount;
        if (c.get(java.util.Calendar.YEAR) == year && c.get(java.util.Calendar.MONTH) == monthIndex) {
            month += amount;
            for (int i = 0; i < COIN_SOURCES.length; i++) {
                sourceMonth[i] += sourceCoinsOn(date, i);
            }
        }
        c.add(java.util.Calendar.DAY_OF_YEAR, -1);
    }
    String avg = String.format(java.util.Locale.getDefault(), "%.1f", total30 / 30.0);
    StringBuilder summary = new StringBuilder();
    summary.append("今日记录：").append(coinsOn(today())).append("金币")
            .append("\n近7天累计：").append(total7).append("金币")
            .append("\n近30天累计：").append(total30).append("金币")
            .append("\n本月累计：").append(month).append("金币")
            .append("\n近30天日均：").append(avg).append("金币")
            .append("\n\n本月来源分类：");
    for (int i = 0; i < COIN_SOURCES.length; i++) {
        summary.append("\n").append(COIN_SOURCES[i]).append("：")
                .append(sourceMonth[i]).append("金币");
    }
    coinSummary.setText(summary.toString());

    updateCoinHistory();
}
private void updateCoinHistory() {
    if (coinHistory == null) return;
    java.text.SimpleDateFormat keyFmt = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
    java.text.SimpleDateFormat labelFmt = new java.text.SimpleDateFormat("MM-dd", java.util.Locale.getDefault());
    java.util.Calendar c = java.util.Calendar.getInstance();
    StringBuilder out = new StringBuilder();
    for (int d=0; d<30; d++) {
        String date = keyFmt.format(c.getTime());
        if (d==0) out.append("今天");
        else out.append(labelFmt.format(c.getTime()));
        out.append("：").append(coinsOn(date)).append("金币");
        if (d<29) out.append("\n");
        c.add(java.util.Calendar.DAY_OF_YEAR,-1);
    }
    coinHistory.setText(out.toString());
}
private void updateTrend() {
        if (coinTrend == null) return;
        java.text.SimpleDateFormat keyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        java.text.SimpleDateFormat labelFmt = new SimpleDateFormat("MM-dd", Locale.getDefault());
        java.util.Calendar c = java.util.Calendar.getInstance();
        int coinMax = 0, completedTotal = 0;
        int[] coinValues = new int[7];
        int[] taskValues = new int[7];
        String[] labels = new String[7];
        for (int i=0; i<7; i++) {
            String date = keyFmt.format(c.getTime());
            labels[i] = i == 0 ? "今天" : labelFmt.format(c.getTime());
            coinValues[i] = coinsOn(date);
            taskValues[i] = completedOn(date);
            coinMax = Math.max(coinMax, coinValues[i]);
            completedTotal += taskValues[i];
            c.add(java.util.Calendar.DAY_OF_YEAR, -1);
        }
        int rate = Math.round(completedTotal * 100f / (7 * TASKS.length));
        StringBuilder out = new StringBuilder();
        out.append("近 7 天任务完成率：").append(rate).append("%（")
           .append(completedTotal).append("/").append(7 * TASKS.length).append(" 项）");
        out.append("\n每日金币：");
        for (int i=6; i>=0; i--) {
            int bars = coinMax == 0 ? 0 : Math.max(1, Math.round(coinValues[i] * 8f / coinMax));
            out.append("\n").append(labels[i]).append("  ");
            if (bars == 0) out.append("—");
            else for (int j=0; j<bars; j++) out.append("▰");
            out.append("  ").append(coinValues[i]);
        }
        out.append("\n提示：统计仅依据你手动录入和勾选的数据。");
        coinTrend.setText(out.toString());
        if (coinChart != null) coinChart.refreshData();
        updateChartSummary();
    }
    private int completedOn(String date) { int n=0; for(int i=0;i<TASKS.length;i++) if(prefs.getBoolean(taskKey(i,date),false)) n++; return n; }
    private void updateProgress() { int n=completedOn(today()); progress.setText("已记录完成 "+n+" / "+TASKS.length+" 项"); }
    private void updateHistory() {
        if (history == null) return;
        StringBuilder b = new StringBuilder();
        java.text.SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        java.util.Calendar c = java.util.Calendar.getInstance();
        int total = 0;
        for (int d=0; d<7; d++) {
            String date = fmt.format(c.getTime()); int n = completedOn(date); total += n;
            if (d > 0) b.append("\n");
            b.append(d == 0 ? "今天" : new SimpleDateFormat("MM-dd", Locale.getDefault()).format(c.getTime()));
            b.append("：").append(n).append("/").append(TASKS.length).append(" 项");
            c.add(java.util.Calendar.DAY_OF_YEAR, -1);
        }
        b.append("\n近 7 天累计：").append(total).append(" 项任务记录完成");
        history.setText(b.toString());
    }
    private void openMusic() { Intent i=getPackageManager().getLaunchIntentForPackage("com.tencent.qqmusic"); if(i!=null) startActivity(i); else Toast.makeText(this,"未检测到QQ音乐，请先安装官方应用",Toast.LENGTH_LONG).show(); }
    private LinearLayout panel() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable glass = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                isDarkTheme()
                        ? new int[]{Color.argb(205, 42, 49, 83), Color.argb(178, 24, 35, 67)}
                        : new int[]{Color.argb(205, 255, 255, 255), Color.argb(178, 225, 238, 255)});
        glass.setCornerRadius(dp(22));
        glass.setStroke(dp(1), isDarkTheme()
                ? Color.argb(185, 170, 190, 255) : Color.argb(205, 255, 255, 255));
        l.setBackground(glass);
        if (android.os.Build.VERSION.SDK_INT >= 21) l.setElevation(dp(5));
        return l;
    }
    private TextView text(String s,int size,boolean bold) { TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(primaryTextColor()); if(bold)t.setTypeface(null,Typeface.BOLD); return t; }
    private void addButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(Color.WHITE);
        GradientDrawable glassButton = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                isDarkTheme()
                        ? new int[]{Color.rgb(74, 78, 157), Color.rgb(20, 116, 143)}
                        : new int[]{Color.argb(205, 93, 111, 225), Color.argb(190, 31, 157, 183)});
        glassButton.setCornerRadius(dp(17));
        glassButton.setStroke(dp(1), isDarkTheme()
                ? Color.argb(210, 190, 205, 255) : Color.argb(210, 255, 255, 255));
        b.setBackground(glassButton);
        if (android.os.Build.VERSION.SDK_INT >= 21) b.setElevation(dp(3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.topMargin = dp(10);
        root.addView(b, lp);
        b.setOnClickListener(listener);
    }

    // Keep backup history separate from the restorable app data so prefs.clear()
    // during restore cannot erase the local history.
    private SharedPreferences backupHistoryPrefs() {
        return getSharedPreferences(PREF + "_backup_history", MODE_PRIVATE);
    }

    private void saveBackupHistory(android.net.Uri uri, int dataCount) throws Exception {
        String fileName = uri.getLastPathSegment();
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) fileName = cursor.getString(index);
            }
        }
        if (fileName == null || fileName.trim().isEmpty()) fileName = "未知文件名";

        SharedPreferences historyPrefs = backupHistoryPrefs();
        JSONArray old = new JSONArray(historyPrefs.getString("items", "[]"));
        JSONArray updated = new JSONArray();
        updated.put(new JSONObject()
                .put("time", System.currentTimeMillis())
                .put("name", fileName)
                .put("count", dataCount));
        for (int i = 0; i < old.length() && updated.length() < 20; i++) {
            updated.put(old.getJSONObject(i));
        }
        if (!historyPrefs.edit().putString("items", updated.toString()).commit()) {
            throw new Exception("备份已写入，但备份历史保存失败");
        }
    }

    private void showBackupHistory() {
        try {
            JSONArray items = new JSONArray(
                    backupHistoryPrefs().getString("items", "[]"));
            if (items.length() == 0) {
                new AlertDialog.Builder(this)
                        .setTitle("备份历史")
                        .setMessage("暂无备份记录")
                        .setPositiveButton("确定", null)
                        .show();
                return;
            }

            final String[] labels = new String[items.length()];
            SimpleDateFormat fmt = new SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                labels[i] = fmt.format(new Date(item.getLong("time")))
                        + "\n" + item.optString("name", "未知文件名")
                        + "（" + item.optInt("count", 0) + " 条）";
            }

            new AlertDialog.Builder(this)
                    .setTitle("备份历史（最近最多 20 次）")
                    .setItems(labels, (dialog, which) -> showBackupHistoryDetail(which))
                    .setNegativeButton("关闭", null)
                    .show();
        } catch (Exception ex) {
            Toast.makeText(this, "读取备份历史失败：" + ex.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showBackupHistoryDetail(int position) {
        try {
            JSONArray items = new JSONArray(
                    backupHistoryPrefs().getString("items", "[]"));
            if (position < 0 || position >= items.length()) {
                Toast.makeText(this, "这条备份记录已不存在", Toast.LENGTH_SHORT).show();
                return;
            }

            JSONObject item = items.getJSONObject(position);
            SimpleDateFormat fmt = new SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            String detail = "备份时间："
                    + fmt.format(new Date(item.getLong("time")))
                    + "\n文件名：" + item.optString("name", "未知文件名")
                    + "\n数据条目：" + item.optInt("count", 0)
                    + "\n\n注意：删除这里只会移除历史记录，不会删除实际备份文件。";

            new AlertDialog.Builder(this)
                    .setTitle("备份详情")
                    .setMessage(detail)
                    .setNegativeButton("关闭", null)
                    .setPositiveButton("删除此记录", (dialog, which) ->
                            confirmDeleteBackupHistory(position))
                    .show();
        } catch (Exception ex) {
            Toast.makeText(this, "读取备份详情失败：" + ex.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void confirmDeleteBackupHistory(int position) {
        new AlertDialog.Builder(this)
                .setTitle("确认删除")
                .setMessage("确定删除这条备份历史记录吗？实际备份文件不会被删除。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (dialog, which) ->
                        deleteBackupHistory(position))
                .show();
    }

    private void deleteBackupHistory(int position) {
        try {
            SharedPreferences historyPrefs = backupHistoryPrefs();
            JSONArray old = new JSONArray(historyPrefs.getString("items", "[]"));
            if (position < 0 || position >= old.length()) {
                Toast.makeText(this, "这条备份记录已不存在", Toast.LENGTH_SHORT).show();
                showBackupHistory();
                return;
            }

            JSONArray updated = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                if (i != position) updated.put(old.getJSONObject(i));
            }

            if (historyPrefs.edit().putString("items", updated.toString()).commit()) {
                Toast.makeText(this, "备份历史记录已删除", Toast.LENGTH_SHORT).show();
                if (updated.length() > 0) showBackupHistory();
                else {
                    new AlertDialog.Builder(this)
                            .setTitle("备份历史")
                            .setMessage("记录已全部删除")
                            .setPositiveButton("确定", null)
                            .show();
                }
            } else {
                Toast.makeText(this, "删除失败，请稍后重试", Toast.LENGTH_LONG).show();
            }
        } catch (Exception ex) {
            Toast.makeText(this, "删除备份历史失败：" + ex.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        try {
            if (requestCode == 7001) {
                JSONObject root = new JSONObject();
                root.put("app", "QQMusicCoinAssistant");
                root.put("version", 1);
                root.put("createdAt", System.currentTimeMillis());
                JSONObject values = new JSONObject();
                for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                    Object v = entry.getValue();
                    JSONObject item = new JSONObject();
                    if (v instanceof String) {
                        item.put("type", "String");
                        item.put("value", v);
                    } else if (v instanceof Boolean) {
                        item.put("type", "Boolean");
                        item.put("value", v);
                    } else if (v instanceof Integer) {
                        item.put("type", "Integer");
                        item.put("value", v);
                    } else if (v instanceof Long) {
                        item.put("type", "Long");
                        item.put("value", v);
                    } else if (v instanceof Float) {
                        item.put("type", "Float");
                        item.put("value", ((Float) v).doubleValue());
                    } else if (v instanceof Set) {
                        item.put("type", "Set");
                        JSONArray a = new JSONArray();
                        for (Object x : (Set<?>) v) a.put(String.valueOf(x));
                        item.put("value", a);
                    } else {
                        throw new Exception("备份中存在不支持的数据类型");
                    }
                    values.put(entry.getKey(), item);
                }
                root.put("data", values);
            root.put("checksum", sha256(canonicalJson(values)));
                try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                    if (out == null) throw new Exception("无法创建备份文件");
                    out.write(root.toString(2).getBytes("UTF-8"));
                    out.flush();
                }
                saveBackupHistory(data.getData(), values.length());
                Toast.makeText(this, "数据备份成功", Toast.LENGTH_LONG).show();
            } else if (requestCode == 7002) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                    if (in == null) throw new Exception("无法读取备份文件");
                    byte[] chunk = new byte[4096];
                    int n;
                    while ((n = in.read(chunk)) != -1) buffer.write(chunk, 0, n);
                }
                JSONObject root = new JSONObject(buffer.toString("UTF-8"));
                if (!"QQMusicCoinAssistant".equals(root.optString("app"))
                        || root.optInt("version", -1) != 1
                        || !root.has("data")) {
                    throw new Exception("备份文件格式不正确");
                }
                JSONObject values = root.getJSONObject("data");
            String restoreMessage;
            if (root.has("checksum")) {
                String expected = root.getString("checksum");
                String actual = sha256(canonicalJson(values));
                if (!expected.matches("(?i)[0-9a-f]{64}") || !expected.equalsIgnoreCase(actual)) {
                    throw new Exception("备份完整性校验失败，未恢复数据");
                }
                restoreMessage = "SHA-256 完整性校验通过。是否继续恢复？";
            } else {
                restoreMessage = "旧版备份没有完整性校验。是否继续恢复？";
            }
                Map<String, Object> restored = new HashMap<>();
                java.util.Iterator<String> keys = values.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject item = values.getJSONObject(key);
                    String type = item.getString("type");
                    Object value;
                    switch (type) {
                        case "String": value = item.getString("value"); break;
                        case "Boolean": value = item.getBoolean("value"); break;
                        case "Integer": value = item.getInt("value"); break;
                        case "Long": value = item.getLong("value"); break;
                        case "Float": value = (float) item.getDouble("value"); break;
                        case "Set":
                            JSONArray a = item.getJSONArray("value");
                            Set<String> set = new HashSet<>();
                            for (int j = 0; j < a.length(); j++) set.add(a.getString(j));
                            value = set;
                            break;
                        default: throw new Exception("备份包含未知数据类型");
                    }
                    restored.put(key, value);
                }
Set<String> coinDates = new HashSet<>();
Set<String> taskDates = new HashSet<>();
for (String key : restored.keySet()) {
    if (key.matches("coins_[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
        coinDates.add(key.substring(6));
    } else if (key.matches("coins_source_[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]+")) {
        coinDates.add(key.substring(13, 23));
    }
    if (key.matches("task_[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]+")) {
        taskDates.add(key.substring(5, 15));
    }
}
int coinRecordCount = coinDates.size();
int taskRecordCount = taskDates.size();
long createdAt = root.optLong("createdAt", 0L);
String backupTime = createdAt > 0
        ? new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(new Date(createdAt))
        : "旧版备份未记录时间";

restoreMessage += "\n备份时间：" + backupTime
        + "\n备份数据条目：" + restored.size()
        + "\n金币记录条目：" + coinRecordCount
        + "\n任务记录条目：" + taskRecordCount
        + "\n\n注意：确认后将覆盖当前应用数据。建议先导出当前数据备份。";
                new AlertDialog.Builder(this)
                    .setTitle("确认恢复数据")
                    .setMessage(restoreMessage)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("确认恢复", (dialog, which) -> {
                        SharedPreferences.Editor e = prefs.edit().clear();
                        for (Map.Entry<String, Object> entry : restored.entrySet()) {
                            Object v = entry.getValue();
                            String k = entry.getKey();
                            if (v instanceof String) e.putString(k, (String) v);
                            else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                            else if (v instanceof Integer) e.putInt(k, (Integer) v);
                            else if (v instanceof Long) e.putLong(k, (Long) v);
                            else if (v instanceof Float) e.putFloat(k, (Float) v);
                            else if (v instanceof Set) {
                                @SuppressWarnings("unchecked")
   Set<String> set = (Set<String>) v;
                                e.putStringSet(k, set);
                            }
                        }
                        if (e.commit()) {
                            ensureToday();
                            refresh();
                            Toast.makeText(this, "数据恢复成功", Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(this, "恢复失败，请检查存储空间", Toast.LENGTH_LONG).show();
                        }
                    }).show();
            }
        } catch (Exception ex) {
            Toast.makeText(this, "备份操作失败：" + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }


private String canonicalJson(Object value) throws Exception {
    if (value instanceof JSONObject) {
        JSONObject object = (JSONObject) value;
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Iterator<String> it = object.keys();
        while (it.hasNext()) names.add(it.next());
        java.util.Collections.sort(names);
        StringBuilder out = new StringBuilder("{");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) out.append(',');
            String name = names.get(i);
            out.append(JSONObject.quote(name)).append(':');
            out.append(canonicalJson(object.get(name)));
        }
        return out.append('}').toString();
    }
    if (value instanceof JSONArray) {
        JSONArray array = (JSONArray) value;
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < array.length(); i++) {
            if (i > 0) out.append(',');
            out.append(canonicalJson(array.get(i)));
        }
        return out.append(']').toString();
    }
    if (value == JSONObject.NULL) return "null";
    if (value instanceof String) return JSONObject.quote((String) value);
    return String.valueOf(value);
}

private String sha256(String value) throws Exception {
    byte[] bytes = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.getBytes("UTF-8"));
    StringBuilder out = new StringBuilder();
    for (byte x : bytes) out.append(String.format(Locale.US, "%02x", x & 255));
    return out.toString();
}

private GradientDrawable bg(int color,int radius) { GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private int dp(int x) { return (int)(x*getResources().getDisplayMetrics().density+0.5f); }

    private void setChartRange(int range) {
        if (range != 7 && range != 30 && range != 0) return;
        chartRange = range;
        if (coinChartTitle != null) {
            coinChartTitle.setText(range == 7 ? "近7天金币趋势"
                : range == 30 ? "近30天金币趋势" : "本月金币趋势");
        }
        updateChartRangeButtons();
        if (coinChart != null) coinChart.refreshData();
        updateChartSummary();
    }

    private void updateChartSummary() {
        if (coinChartSummary == null) return;
        java.util.Calendar c = java.util.Calendar.getInstance();
        int count = chartRange == 0
            ? c.get(java.util.Calendar.DAY_OF_MONTH) : chartRange;
        if (chartRange == 0) {
            c.set(java.util.Calendar.DAY_OF_MONTH, 1);
        } else {
            c.add(java.util.Calendar.DAY_OF_YEAR, -(count - 1));
        }
        int total = 0;
        int max = 0;
        for (int i = 0; i < count; i++) {
            int amount = coinsOn(
                new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    .format(c.getTime()));
            total += amount;
            max = Math.max(max, amount);
            c.add(java.util.Calendar.DAY_OF_YEAR, 1);
        }
        String rangeName = chartRange == 7 ? "近7天"
            : chartRange == 30 ? "近30天" : "本月";
        String average = String.format(Locale.getDefault(), "%.1f",
            total / (double) count);
        coinChartSummary.setText(rangeName + "统计：总计 " + total
            + " 金币  |  日均 " + average + " 金币  |  单日最高 "
            + max + " 金币");
    }

    private void updateChartRangeButtons() {
        if (chartRangeButtons == null) return;
        int[] ranges = {7, 30, 0};
        for (int i = 0; i < chartRangeButtons.length; i++) {
            TextView chip = chartRangeButtons[i];
            if (chip == null) continue;
            boolean selected = chartRange == ranges[i];
            chip.setBackground(bg(selected
                ? (isDarkTheme() ? Color.rgb(75,100,185) : Color.rgb(91,108,220))
                : (isDarkTheme() ? Color.rgb(48,55,78) : Color.rgb(232,237,247)), 12));
            chip.setTextColor(selected ? Color.WHITE : secondaryTextColor());
        }
    }

    private class CoinChartView extends View {
        private final android.graphics.Paint paint =
            new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int[] values = new int[31];
        private final String[] labels = new String[31];
        private int count = 7;

        CoinChartView() {
            super(MainActivity.this);
            refreshData();
        }

        void refreshData() {
            java.text.SimpleDateFormat keyFormat =
                new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            java.text.SimpleDateFormat labelFormat =
                new java.text.SimpleDateFormat("MM-dd", Locale.getDefault());
            java.util.Calendar calendar = java.util.Calendar.getInstance();

            count = chartRange == 0
                ? calendar.get(java.util.Calendar.DAY_OF_MONTH) : chartRange;

            if (chartRange == 0) {
                calendar.set(java.util.Calendar.DAY_OF_MONTH, 1);
            } else {
                calendar.add(java.util.Calendar.DAY_OF_YEAR, -(count - 1));
            }

            for (int i = 0; i < values.length; i++) {
                values[i] = 0;
                labels[i] = "";
            }

            for (int i = 0; i < count; i++) {
                String date = keyFormat.format(calendar.getTime());
                values[i] = coinsOn(date);
                if (i == count - 1) {
                    labels[i] = "今天";
                } else if (count <= 7) {
                    labels[i] = labelFormat.format(calendar.getTime());
                } else {
                    labels[i] = String.valueOf(
                        calendar.get(java.util.Calendar.DAY_OF_MONTH));
                }
                calendar.add(java.util.Calendar.DAY_OF_YEAR, 1);
            }
            invalidate();
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            float left = dp(34);
            float right = getWidth() - dp(8);
            float top = dp(22);
            float bottom = getHeight() - dp(30);
            float chartHeight = bottom - top;
            if (chartHeight <= 0 || right <= left || count <= 0) return;

            int max = 0;
            for (int i = 0; i < count; i++) {
                max = Math.max(max, values[i]);
            }
            int scaleMax = max == 0 ? 10 : (int)Math.ceil(max / 10.0) * 10;
            if (scaleMax == 0) scaleMax = 10;

            paint.setStrokeWidth(dp(1));
            paint.setColor(isDarkTheme()
                ? Color.rgb(76,88,125) : Color.rgb(205,215,230));
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setTextSize(dp(10));
            paint.setTextAlign(android.graphics.Paint.Align.RIGHT);

            for (int i = 0; i <= 4; i++) {
                float y = bottom - chartHeight * i / 4f;
                canvas.drawLine(left,y,right,y,paint);
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(mutedTextColor());
                canvas.drawText(String.valueOf(scaleMax * i / 4),
                    left - dp(6),y + dp(4),paint);
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setColor(isDarkTheme()
                    ? Color.rgb(76,88,125) : Color.rgb(205,215,230));
            }

            float slot = (right - left) / count;
            float barWidth = Math.max(dp(2), Math.min(dp(18), slot * 0.58f));

            for (int i = 0; i < count; i++) {
                float center = left + slot * (i + 0.5f);
                float barHeight = chartHeight * values[i] / (float)scaleMax;
                float barTop = bottom - barHeight;

                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(isDarkTheme()
                    ? Color.rgb(116,151,255) : Color.rgb(93,111,230));
                if (values[i] > 0) {
                    canvas.drawRoundRect(center - barWidth / 2,barTop,
                        center + barWidth / 2,bottom,dp(5),dp(5),paint);
                }

                paint.setColor(secondaryTextColor());
                paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                paint.setTextSize(dp(10));
                if (values[i] > 0 && (count <= 7 || i % 5 == 0
                        || i == count - 1)) {
                    canvas.drawText(String.valueOf(values[i]),center,
                        Math.max(top - dp(3),barTop - dp(5)),paint);
                }

                if (count <= 7 || i % 5 == 0 || i == count - 1) {
                    canvas.drawText(labels[i],center,getHeight() - dp(8),paint);
                }
            }
        }
    }

}
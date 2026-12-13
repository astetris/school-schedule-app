package __PACKAGE_NAME__;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class TodayWidgetProvider extends AppWidgetProvider {

    private static final int MAX_CARD_SLOTS = 6;

    public static void refreshAllWidgets(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName component = new ComponentName(context, TodayWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(component);
        if (ids != null && ids.length > 0) {
            for (int id : ids) {
                updateAppWidget(context, manager, id);
            }
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && intent.getAction() != null) {
            String act = intent.getAction();
            if (Intent.ACTION_DATE_CHANGED.equals(act)
                    || Intent.ACTION_TIME_CHANGED.equals(act)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(act)) {
                refreshAllWidgets(context);
            }
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    private static String formatDisplayDate(String isoDate) {
        try {
            SimpleDateFormat inFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN);
            inFmt.setTimeZone(TimeZone.getTimeZone("Asia/Tokyo"));
            Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tokyo"));
            cal.setTime(inFmt.parse(isoDate));
            String[] dows = {"", "日", "月", "火", "水", "木", "金", "土"};
            int m = cal.get(Calendar.MONTH) + 1;
            int d = cal.get(Calendar.DAY_OF_MONTH);
            String dow = dows[cal.get(Calendar.DAY_OF_WEEK)];
            return m + "/" + d + "(" + dow + ")";
        } catch (Exception e) {
            return isoDate;
        }
    }

    static void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today_schedule);

        int[] rowIds = {
            R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2,
            R.id.widget_row_3, R.id.widget_row_4, R.id.widget_row_5
        };
        int[] timeIds = {
            R.id.widget_row_time_0, R.id.widget_row_time_1, R.id.widget_row_time_2,
            R.id.widget_row_time_3, R.id.widget_row_time_4, R.id.widget_row_time_5
        };
        int[] roomIds = {
            R.id.widget_row_room_0, R.id.widget_row_room_1, R.id.widget_row_room_2,
            R.id.widget_row_room_3, R.id.widget_row_room_4, R.id.widget_row_room_5
        };
        int[] nameIds = {
            R.id.widget_row_name_0, R.id.widget_row_name_1, R.id.widget_row_name_2,
            R.id.widget_row_name_3, R.id.widget_row_name_4, R.id.widget_row_name_5
        };

        for (int i = 0; i < MAX_CARD_SLOTS; i++) {
            views.setViewVisibility(rowIds[i], View.GONE);
        }
        views.setViewVisibility(R.id.widget_more_text, View.GONE);
        views.setViewVisibility(R.id.widget_empty_box, View.GONE);

        try {
            TimeZone tz = TimeZone.getTimeZone("Asia/Tokyo");
            Calendar now = Calendar.getInstance(tz);
            SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN);
            isoFmt.setTimeZone(tz);
            String todayKey = isoFmt.format(now.getTime());
            String todayDisp = formatDisplayDate(todayKey);

            SharedPreferences prefs = context.getSharedPreferences(WidgetBridgePlugin.PREFS_NAME, Context.MODE_PRIVATE);
            String payloadStr = prefs.getString("payloadJson", "");
            String updatedAt = prefs.getString("updatedAt", "");

            String titleText = "📅 " + todayDisp + " 予定";
            String badgeText = "0コマ";
            String subtitleText = "時間割プロ";

            if (payloadStr == null || payloadStr.trim().isEmpty()) {
                views.setViewVisibility(R.id.widget_empty_box, View.VISIBLE);
                views.setTextViewText(R.id.widget_empty_title, "データ未同期");
                views.setTextViewText(R.id.widget_empty_body, "アプリを一度開くと、今日の予定がここに自動表示されます。");
            } else {
                JSONObject root = new JSONObject(payloadStr);
                if (root.has(todayKey)) {
                    JSONObject dayObj = root.getJSONObject(todayKey);
                    String dayTitle = dayObj.optString("title", "スクーリング");
                    JSONArray items = dayObj.optJSONArray("items");
                    JSONArray lines = dayObj.optJSONArray("lines");

                    int count = (items != null) ? items.length() : ((lines != null) ? lines.length() : 0);
                    badgeText = count + "コマ";
                    subtitleText = dayTitle;

                    if (count == 0) {
                        views.setViewVisibility(R.id.widget_empty_box, View.VISIBLE);
                        views.setTextViewText(R.id.widget_empty_title, "☕ 本日の受講予定なし");
                        views.setTextViewText(R.id.widget_empty_body, "本日の開講日に選択済みの授業はありません。");
                    } else {
                        int displayCount = Math.min(count, MAX_CARD_SLOTS);
                        for (int i = 0; i < displayCount; i++) {
                            String timeLabel = "";
                            String roomLabel = "";
                            String nameLabel = "";

                            if (items != null && i < items.length()) {
                                JSONObject it = items.optJSONObject(i);
                                if (it != null) {
                                    String period = it.optString("period", "").trim();
                                    String time = it.optString("time", "").trim();
                                    String name = it.optString("name", "").trim();
                                    String room = it.optString("room", "").trim();

                                    timeLabel = time.isEmpty() ? period : (period + "  " + time);
                                    roomLabel = room.isEmpty() ? "" : ("📍 " + room);
                                    nameLabel = name;
                                }
                            } else if (lines != null && i < lines.length()) {
                                String rawLine = lines.optString(i, "").trim();
                                String[] roomSplit = rawLine.split(" / ", 2);
                                String left = roomSplit[0].trim();
                                if (roomSplit.length > 1) {
                                    roomLabel = "📍 " + roomSplit[1].trim();
                                }
                                String[] parts = left.split(" ", 3);
                                if (parts.length >= 3) {
                                    timeLabel = parts[0] + "  " + parts[1];
                                    nameLabel = parts[2];
                                } else {
                                    timeLabel = "受講予定";
                                    nameLabel = left;
                                }
                            }

                            views.setViewVisibility(rowIds[i], View.VISIBLE);
                            views.setTextViewText(timeIds[i], timeLabel);
                            views.setTextViewText(nameIds[i], nameLabel);
                            if (roomLabel.isEmpty()) {
                                views.setViewVisibility(roomIds[i], View.GONE);
                            } else {
                                views.setViewVisibility(roomIds[i], View.VISIBLE);
                                views.setTextViewText(roomIds[i], roomLabel);
                            }
                        }

                        if (count > MAX_CARD_SLOTS) {
                            views.setViewVisibility(R.id.widget_more_text, View.VISIBLE);
                            views.setTextViewText(
                                R.id.widget_more_text,
                                "＋ほか " + (count - MAX_CARD_SLOTS) + " コマ（タップで全件表示）"
                            );
                        }
                    }
                } else {
                    badgeText = "開講なし";
                    subtitleText = "本日はスクーリング開講予定なし";
                    views.setViewVisibility(R.id.widget_empty_box, View.VISIBLE);
                    views.setTextViewText(R.id.widget_empty_title, "☕ 本日は開講予定なし");

                    List<String> keys = new ArrayList<>();
                    Iterator<String> it = root.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        if (k.compareTo(todayKey) > 0) {
                            keys.add(k);
                        }
                    }
                    Collections.sort(keys);

                    if (!keys.isEmpty()) {
                        String nextKey = keys.get(0);
                        JSONObject nextObj = root.getJSONObject(nextKey);
                        String nextTitle = nextObj.optString("title", "スクーリング");
                        JSONArray nextItems = nextObj.optJSONArray("items");
                        JSONArray nextLines = nextObj.optJSONArray("lines");
                        int nextCnt = (nextItems != null) ? nextItems.length() : ((nextLines != null) ? nextLines.length() : 0);

                        StringBuilder sb = new StringBuilder();
                        sb.append("▶ 次回: ").append(formatDisplayDate(nextKey))
                          .append(" ").append(nextTitle)
                          .append("（").append(nextCnt).append("コマ）");

                        int preview = Math.min(nextCnt, 4);
                        for (int i = 0; i < preview; i++) {
                            if (nextItems != null && i < nextItems.length()) {
                                JSONObject ni = nextItems.optJSONObject(i);
                                if (ni != null) {
                                    String p = ni.optString("period", "");
                                    String n = ni.optString("name", "");
                                    String r = ni.optString("room", "");
                                    sb.append("\n• ").append(p).append(" ").append(n);
                                    if (!r.isEmpty()) sb.append("（").append(r).append("）");
                                }
                            } else if (nextLines != null && i < nextLines.length()) {
                                sb.append("\n• ").append(nextLines.optString(i, ""));
                            }
                        }
                        if (nextCnt > preview) {
                            sb.append("\n…ほか ").append(nextCnt - preview).append(" コマ");
                        }
                        views.setTextViewText(R.id.widget_empty_body, sb.toString());
                    } else {
                        views.setTextViewText(R.id.widget_empty_body, "今後のスクーリング予定は登録されていません。");
                    }
                }
            }

            views.setTextViewText(R.id.widget_title, titleText);
            views.setTextViewText(R.id.widget_badge, badgeText);
            views.setTextViewText(R.id.widget_subtitle, subtitleText);

            String footer = (updatedAt != null && !updatedAt.isEmpty())
                ? ("同期 " + updatedAt + " ・ タップで開く")
                : "タップして時間割プロを開く";
            views.setTextViewText(R.id.widget_footer, footer);
        } catch (Exception e) {
            views.setViewVisibility(R.id.widget_empty_box, View.VISIBLE);
            views.setTextViewText(R.id.widget_empty_title, "読み込みエラー");
            views.setTextViewText(R.id.widget_empty_body, "アプリを開いて同期してください。");
        }

        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, launchIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }
}

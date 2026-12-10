package __PACKAGE_NAME__;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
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

            String titleText = "📅 " + todayDisp + " 今日の予定";
            String badgeText = "0コマ";
            String subtitleText = "時間割プロ";
            String bodyText = "アプリを一度開くと、今日の予定がここに自動表示されます。";

            if (payloadStr != null && !payloadStr.trim().isEmpty()) {
                JSONObject root = new JSONObject(payloadStr);
                if (root.has(todayKey)) {
                    JSONObject dayObj = root.getJSONObject(todayKey);
                    String dayTitle = dayObj.optString("title", "スクーリング");
                    JSONArray lines = dayObj.optJSONArray("lines");
                    int count = (lines != null) ? lines.length() : 0;

                    badgeText = count + "コマ";
                    subtitleText = dayTitle;

                    if (count == 0) {
                        bodyText = "本日の開講に選択済みの受講予定はありません。";
                    } else {
                        StringBuilder sb = new StringBuilder();
                        int limit = Math.min(count, 6);
                        for (int i = 0; i < limit; i++) {
                            if (i > 0) sb.append("\n");
                            sb.append("• ").append(lines.optString(i, ""));
                        }
                        if (count > limit) {
                            sb.append("\n…ほか ").append(count - limit).append(" 件");
                        }
                        bodyText = sb.toString();
                    }
                } else {
                    badgeText = "開講なし";
                    subtitleText = "本日はスクーリング開講予定なし";
                    StringBuilder sb = new StringBuilder("☕ 本日はスクーリングの開講予定はありません。");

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
                        JSONArray nextLines = nextObj.optJSONArray("lines");
                        int nextCnt = (nextLines != null) ? nextLines.length() : 0;
                        sb.append("\n\n▶ 次回: ").append(formatDisplayDate(nextKey))
                          .append(" ").append(nextTitle)
                          .append("（").append(nextCnt).append("コマ）");
                        int preview = Math.min(nextCnt, 2);
                        for (int i = 0; i < preview; i++) {
                            sb.append("\n• ").append(nextLines.optString(i, ""));
                        }
                    }
                    bodyText = sb.toString();
                }
            }

            views.setTextViewText(R.id.widget_title, titleText);
            views.setTextViewText(R.id.widget_badge, badgeText);
            views.setTextViewText(R.id.widget_subtitle, subtitleText);
            views.setTextViewText(R.id.widget_body, bodyText);

            String footer = (updatedAt != null && !updatedAt.isEmpty())
                ? ("同期 " + updatedAt + " ・ タップで開く")
                : "タップして時間割プロを開く";
            views.setTextViewText(R.id.widget_footer, footer);
        } catch (Exception e) {
            views.setTextViewText(R.id.widget_body, "予定データの読み込みに失敗しました。アプリを開いて同期してください。");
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

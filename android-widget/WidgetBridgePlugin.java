package __PACKAGE_NAME__;

import android.content.Context;
import android.content.SharedPreferences;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridgePlugin extends Plugin {
    public static final String PREFS_NAME = "jikanwari_widget_prefs";

    @PluginMethod
    public void updateWidget(PluginCall call) {
        String payloadJson = call.getString("payloadJson", "{}");
        String updatedAt = call.getString("updatedAt", "");

        Context ctx = getContext();
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
            .putString("payloadJson", payloadJson)
            .putString("updatedAt", updatedAt)
            .apply();

        TodayWidgetProvider.refreshAllWidgets(ctx);
        call.resolve();
    }
}

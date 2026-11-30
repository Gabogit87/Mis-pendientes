package com.gabo.mispendientes;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class PendientesWidget extends AppWidgetProvider {
    private static final int[] ROWS = {R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6};
    private static final int[] TXT = {R.id.w_t1, R.id.w_t2, R.id.w_t3, R.id.w_t4, R.id.w_t5, R.id.w_t6};
    private static final int[] DAT = {R.id.w_d1, R.id.w_d2, R.id.w_d3, R.id.w_d4, R.id.w_d5, R.id.w_d6};

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(ctx));
    }

    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, PendientesWidget.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews v = build(ctx);
        for (int id : ids) mgr.updateAppWidget(id, v);
    }

    private static class Item {
        String id, cliente, tarea, fecha, prioridad; long creado; int diff = Integer.MAX_VALUE;
    }

    private static int prk(String p) { return "alta".equals(p) ? 0 : "baja".equals(p) ? 2 : 1; }

    private static PendingIntent open(Context ctx, String action, String itemId, int req) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.setAction("com.gabo.mispendientes.WIDGET");
        i.putExtra("widget_action", action);
        if (itemId != null) i.putExtra("widget_item", itemId);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static RemoteViews build(Context ctx) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_pendientes);
        v.setOnClickPendingIntent(R.id.w_header, open(ctx, "open", null, 1));
        v.setOnClickPendingIntent(R.id.w_add, open(ctx, "new", null, 2));

        List<Item> list = new ArrayList<>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE);
            String raw = sp.getString("mis-pendientes-v1", null);
            if (raw != null) {
                JSONArray arr = new JSONObject(raw).optJSONArray("items");
                Calendar c = Calendar.getInstance();
                c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
                long today = c.getTimeInMillis();
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                for (int i = 0; arr != null && i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    if ("listo".equals(o.optString("estado"))) continue;
                    Item it = new Item();
                    it.id = o.optString("id");
                    it.cliente = o.optString("cliente", "");
                    it.tarea = o.optString("tarea", "").split("\n")[0];
                    it.fecha = o.optString("fecha", "");
                    it.prioridad = o.optString("prioridad", "media");
                    it.creado = o.optLong("creado", 0);
                    if (!it.fecha.isEmpty()) {
                        try {
                            Date d = f.parse(it.fecha);
                            it.diff = (int) Math.round((d.getTime() - today) / 86400000.0);
                        } catch (Exception ignored) {}
                    }
                    list.add(it);
                }
            }
        } catch (Exception ignored) {}

        Collections.sort(list, (a, b) -> {
            int p = prk(a.prioridad) - prk(b.prioridad);
            if (p != 0) return p;
            if (a.diff != b.diff) return Integer.compare(a.diff, b.diff);
            return Long.compare(a.creado, b.creado);
        });

        int atr = 0, hoy = 0;
        for (Item it : list) { if (it.diff < 0) atr++; else if (it.diff == 0) hoy++; }
        StringBuilder sb = new StringBuilder();
        if (atr > 0) sb.append("🔴 ").append(atr).append(atr == 1 ? " atrasado · " : " atrasados · ");
        if (hoy > 0) sb.append("🟠 ").append(hoy).append(" hoy · ");
        sb.append(list.size()).append(list.size() == 1 ? " abierto" : " abiertos");
        v.setTextViewText(R.id.w_counts, sb.toString());

        v.setViewVisibility(R.id.w_empty, list.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEE d MMM", new Locale("es", "EC"));
        SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        for (int i = 0; i < ROWS.length; i++) {
            if (i >= list.size()) { v.setViewVisibility(ROWS[i], android.view.View.GONE); continue; }
            Item it = list.get(i);
            v.setViewVisibility(ROWS[i], android.view.View.VISIBLE);
            String pre = "alta".equals(it.prioridad) ? "🔥 " : "";
            String title = pre + (it.cliente.isEmpty() ? "" : it.cliente + ": ") + it.tarea;
            v.setTextViewText(TXT[i], title);
            String dl; int col;
            if (it.diff == Integer.MAX_VALUE) { dl = "Sin fecha"; col = Color.parseColor("#94A3B8"); }
            else if (it.diff < 0) { dl = "Atrasado " + (-it.diff) + "d"; col = Color.parseColor("#DC2626"); }
            else if (it.diff == 0) { dl = "Hoy"; col = Color.parseColor("#EA580C"); }
            else if (it.diff == 1) { dl = "Mañana"; col = Color.parseColor("#D97706"); }
            else {
                String s;
                try { s = dayFmt.format(isoFmt.parse(it.fecha)).replace(".", ""); } catch (Exception e) { s = it.fecha; }
                dl = s; col = Color.parseColor("#64748B");
            }
            v.setTextViewText(DAT[i], dl);
            v.setTextColor(DAT[i], col);
            v.setOnClickPendingIntent(ROWS[i], open(ctx, "item", it.id, 100 + i));
        }
        return v;
    }
}

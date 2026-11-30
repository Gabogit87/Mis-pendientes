package com.gabo.mispendientes;

import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

@CapacitorPlugin(name = "ShareReceiver")
public class ShareReceiverPlugin extends Plugin {
    private static String pendingText = null;
    private static String pendingSubject = null;
    private static boolean pendingIsFile = false;
    private static String pendingAction = null;
    private static String pendingItem = null;
    private static ShareReceiverPlugin instance = null;

    @Override
    public void load() {
        instance = this;
    }

    static synchronized void setPending(String text, String subject, boolean isFile) {
        pendingText = text;
        pendingSubject = subject;
        pendingIsFile = isFile;
        if (instance != null) {
            instance.notifyListeners("shared", new JSObject(), false);
        }
    }

    static synchronized void setAction(String action, String item) {
        pendingAction = action;
        pendingItem = item;
        if (instance != null) {
            instance.notifyListeners("shared", new JSObject(), false);
        }
    }

    @PluginMethod
    public void refreshWidget(PluginCall call) {
        try { PendientesWidget.refreshAll(getContext()); } catch (Exception ignored) {}
        call.resolve();
    }

    @PluginMethod
    public void getShared(PluginCall call) {
        JSObject ret = new JSObject();
        synchronized (ShareReceiverPlugin.class) {
            ret.put("text", pendingText);
            ret.put("subject", pendingSubject);
            ret.put("isFile", pendingIsFile);
            ret.put("action", pendingAction);
            ret.put("itemId", pendingItem);
            pendingAction = null;
            pendingItem = null;
            pendingText = null;
            pendingSubject = null;
            pendingIsFile = false;
        }
        call.resolve(ret);
    }

    @PluginMethod
    public void shareFile(PluginCall call) {
        String text = call.getString("text", "");
        String name = call.getString("name", "pendientes.txt");
        try {
            File dir = new File(getContext().getCacheDir(), "export");
            dir.mkdirs();
            File f = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", f);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, name);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, "Exportar pendientes");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getActivity().startActivity(chooser);
            call.resolve();
        } catch (Exception e) {
            call.reject("No se pudo exportar: " + e.getMessage());
        }
    }
}

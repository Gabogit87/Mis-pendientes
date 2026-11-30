package com.gabo.mispendientes;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(ShareReceiverPlugin.class);
        super.onCreate(savedInstanceState);
        handleShare(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShare(intent);
    }

    private void handleShare(Intent intent) {
        if (intent == null) return;
        String wa = intent.getStringExtra("widget_action");
        if (wa != null) {
            ShareReceiverPlugin.setAction(wa, intent.getStringExtra("widget_item"));
            intent.removeExtra("widget_action");
            return;
        }
        if (!Intent.ACTION_SEND.equals(intent.getAction())) return;
        String text = null;
        boolean isFile = false;
        Uri uri = null;
        try { uri = intent.getParcelableExtra(Intent.EXTRA_STREAM); } catch (Exception ignored) {}
        if (uri != null) {
            text = readUri(uri);
            isFile = text != null;
        }
        if (text == null) {
            CharSequence cs = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
            if (cs != null) text = cs.toString();
        }
        if (text == null || text.trim().isEmpty()) return;
        ShareReceiverPlugin.setPending(text, intent.getStringExtra(Intent.EXTRA_SUBJECT), isFile);
        intent.setAction(Intent.ACTION_MAIN);
    }

    private String readUri(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[4096];
            int n;
            while ((n = r.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > 500000) break;
            }
            String s = sb.toString();
            if (s.length() > 0 && s.charAt(0) == '﻿') s = s.substring(1);
            return s;
        } catch (Exception e) {
            return null;
        }
    }
}

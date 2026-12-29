package com.legacy.tubelite;

import android.content.Context;
import android.content.SharedPreferences;

public class AppConfig {
    private static final String PREFS_NAME = "tubelite_prefs";
    private static final String KEY_API_URL = "api_base_url";
    private static final String KEY_API_TYPE = "api_type";
    private static final String KEY_INVIDIOUS_LOCAL = "invidious_local";
    private static final String KEY_LOCAL_RELAY = "local_relay";
    private static final String KEY_LEGACY_SSL = "legacy_ssl";

    public static final String TYPE_INVIDIOUS = "invidious";
    public static final String TYPE_PIPED = "piped";
    public static final String DEFAULT_INVIDIOUS_URL = "https://inv.nadeko.net";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getApiUrl(Context ctx) {
        String raw = prefs(ctx).getString(KEY_API_URL, DEFAULT_INVIDIOUS_URL);
        if (raw == null) {
            raw = DEFAULT_INVIDIOUS_URL;
        }
        raw = raw.trim();
        while (raw.endsWith("/")) {
            raw = raw.substring(0, raw.length() - 1);
        }
        return raw.isEmpty() ? DEFAULT_INVIDIOUS_URL : raw;
    }

    public static void setApiUrl(Context ctx, String url) {
        String clean = (url == null) ? DEFAULT_INVIDIOUS_URL : url.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        if (clean.isEmpty()) {
            clean = DEFAULT_INVIDIOUS_URL;
        }
        prefs(ctx).edit().putString(KEY_API_URL, clean).apply();
    }

    public static String getApiType(Context ctx) {
        return prefs(ctx).getString(KEY_API_TYPE, TYPE_INVIDIOUS);
    }

    public static void setApiType(Context ctx, String type) {
        prefs(ctx).edit().putString(KEY_API_TYPE, type).apply();
    }

    public static boolean isInvidiousLocalProxy(Context ctx) {
        return prefs(ctx).getBoolean(KEY_INVIDIOUS_LOCAL, true);
    }

    public static void setInvidiousLocalProxy(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_INVIDIOUS_LOCAL, enabled).apply();
    }

    public static boolean isLocalHttpRelay(Context ctx) {
        return prefs(ctx).getBoolean(KEY_LOCAL_RELAY, true);
    }

    public static void setLocalHttpRelay(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_LOCAL_RELAY, enabled).apply();
    }

    public static boolean isLegacySslEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_LEGACY_SSL, false);
    }

    public static void setLegacySslEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_LEGACY_SSL, enabled).apply();
    }
}

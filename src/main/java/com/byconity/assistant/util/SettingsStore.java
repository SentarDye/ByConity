package com.byconity.assistant.util;

import com.byconity.assistant.model.AppSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * 使用 java.util.prefs.Preferences 持久化应用设置。
 */
public final class SettingsStore {

    private static final Preferences PREFS = Preferences.userRoot().node("com/byconity/assistant");
    private static final int MAX_RECENT = 20;
    /** 已删除功能遗留在注册表中的键，保存时顺手清理，避免残留旧设置信息。 */
    private static final String[] LEGACY_KEYS = {
            "rememberWindow", "minimizeToTray", "toggleShortcut", "searchShortcut", "logDirectory"
    };

    private SettingsStore() {
    }

    public static AppSettings load() {
        AppSettings s = AppSettings.defaults();
        s.theme = PREFS.get("theme", s.theme);
        s.backgroundOpacity = PREFS.getDouble("backgroundOpacity", s.backgroundOpacity);
        s.fontSize = PREFS.getInt("fontSize", s.fontSize);
        s.alwaysOnTop = PREFS.getBoolean("alwaysOnTop", s.alwaysOnTop);
        s.windowX = getNullableDouble("windowX");
        s.windowY = getNullableDouble("windowY");
        s.windowWidth = getNullableDouble("windowWidth");
        s.windowHeight = getNullableDouble("windowHeight");
        s.favorites.addAll(readList("favorites"));
        s.recent.addAll(readList("recent"));
        s.learned.addAll(readList("learned"));
        s.agentUrl = PREFS.get("agentUrl", s.agentUrl);
        s.agentProjectId = PREFS.get("agentProjectId", s.agentProjectId);
        s.agentSessionId = PREFS.get("agentSessionId", s.agentSessionId);
        s.agentToken = PREFS.get("agentToken", s.agentToken);
        s.robotX = getNullableDouble("robotX");
        s.robotY = getNullableDouble("robotY");
        s.clamp();
        return s;
    }

    public static void save(AppSettings s) {
        s.clamp();
        PREFS.put("theme", s.theme);
        PREFS.putDouble("backgroundOpacity", s.backgroundOpacity);
        PREFS.putInt("fontSize", s.fontSize);
        PREFS.putBoolean("alwaysOnTop", s.alwaysOnTop);
        putNullableDouble("windowX", s.windowX);
        putNullableDouble("windowY", s.windowY);
        putNullableDouble("windowWidth", s.windowWidth);
        putNullableDouble("windowHeight", s.windowHeight);
        writeList("favorites", s.favorites);
        writeList("recent", s.recent);
        writeList("learned", s.learned);
        PREFS.put("agentUrl", s.agentUrl);
        PREFS.put("agentProjectId", s.agentProjectId);
        PREFS.put("agentSessionId", s.agentSessionId);
        PREFS.put("agentToken", s.agentToken == null ? "" : s.agentToken);
        putNullableDouble("robotX", s.robotX);
        putNullableDouble("robotY", s.robotY);
        for (String key : LEGACY_KEYS) {
            PREFS.remove(key);
        }
        flush();
    }

    public static void noteRecent(AppSettings s, String id) {
        s.recent.remove(id);
        s.recent.add(0, id);
        while (s.recent.size() > MAX_RECENT) {
            s.recent.remove(s.recent.size() - 1);
        }
        save(s);
    }

    /** 切换「已掌握」标记；返回切换后的状态（true=已标记掌握）。 */
    public static boolean toggleLearned(AppSettings s, String id) {
        boolean learned;
        if (s.learned.contains(id)) {
            s.learned.remove(id);
            learned = false;
        } else {
            s.learned.add(id);
            learned = true;
        }
        save(s);
        return learned;
    }

    private static Double getNullableDouble(String key) {
        String raw = PREFS.get(key, null);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void putNullableDouble(String key, Double value) {
        if (value == null) {
            PREFS.remove(key);
        } else {
            PREFS.put(key, String.valueOf(value));
        }
    }

    private static List<String> readList(String key) {
        String raw = PREFS.get(key, "");
        if (raw.isBlank()) {
            return List.of();
        }
        return readJsonStrings(Json.parse(raw));
    }

    private static List<String> readJsonStrings(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    out.add(String.valueOf(o));
                }
            }
        } else if (value instanceof String s && !s.isBlank()) {
            for (String part : s.split(",")) {
                String p = part.trim();
                if (!p.isEmpty()) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    private static void writeList(String key, Iterable<String> values) {
        List<String> list = new ArrayList<>();
        values.forEach(list::add);
        PREFS.put(key, Json.stringify(list));
    }

    private static void flush() {
        try {
            PREFS.flush();
        } catch (BackingStoreException e) {
            // 持久化失败不影响当前会话使用
        }
    }
}

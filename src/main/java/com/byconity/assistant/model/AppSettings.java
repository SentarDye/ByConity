package com.byconity.assistant.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 应用设置（不修改任何 Windows 系统设置）。
 */
public final class AppSettings {

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final int MIN_FONT_SIZE = 11;
    public static final int MAX_FONT_SIZE = 20;
    public static final double MIN_OPACITY = 0.72;
    public static final double MAX_OPACITY = 1.0;

    public String theme = THEME_LIGHT;
    /** 主面板背景不透明度 0.72 ~ 1.00，保证文字可读性 */
    public double backgroundOpacity = 0.96;
    public int fontSize = 13;
    public boolean alwaysOnTop = false;

    /** 窗口几何：x, y, width, height；null 表示未记录 */
    public Double windowX = null;
    public Double windowY = null;
    public Double windowWidth = 1060.0;
    public Double windowHeight = 720.0;

    public Set<String> favorites = new LinkedHashSet<>();
    public List<String> recent = new ArrayList<>();
    public Set<String> learned = new LinkedHashSet<>();

    /** 智能体接口配置（Coze 部署的 /stream_run）。Token 仅保存在本机。 */
    public String agentUrl = "https://nfnd642zny.coze.site/stream_run";
    public String agentProjectId = "7722377604149411840";
    public String agentSessionId = "DioGk5i7ZB6x-qZQD31B1";
    public String agentToken = "";

    /** 悬浮机器人位置（窗口内坐标，null 表示使用默认位置） */
    public Double robotX = null;
    public Double robotY = null;

    public static AppSettings defaults() {
        return new AppSettings();
    }

    public void clamp() {
        if (!THEME_DARK.equals(theme)) {
            theme = THEME_LIGHT;
        }
        backgroundOpacity = Math.max(MIN_OPACITY, Math.min(MAX_OPACITY, backgroundOpacity));
        fontSize = Math.max(MIN_FONT_SIZE, Math.min(MAX_FONT_SIZE, fontSize));
        if (windowWidth == null || windowWidth < 820) {
            windowWidth = 1060.0;
        }
        if (windowHeight == null || windowHeight < 560) {
            windowHeight = 720.0;
        }
        if (agentUrl == null || agentUrl.isBlank()) {
            agentUrl = "https://nfnd642zny.coze.site/stream_run";
        }
        if (agentProjectId == null || agentProjectId.isBlank()) {
            agentProjectId = "7722377604149411840";
        }
        if (agentSessionId == null || agentSessionId.isBlank()) {
            agentSessionId = "DioGk5i7ZB6x-qZQD31B1";
        }
        agentToken = agentToken == null ? "" : agentToken.trim();
        if ("<YOUR_TOKEN>".equals(agentToken)) {
            // 示例代码中的占位符，不应作为真实 Token 发送
            agentToken = "";
        }
    }
}

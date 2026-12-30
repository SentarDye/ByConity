package com.byconity.assistant;

import javafx.application.Application;

/**
 * 无控制台窗口启动入口（配合 jpackage 不使用 --win-console，运行时不出现 cmd 黑框）。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        try {
            // 系统托盘需要 AWT；保留 JavaFX 作为 GUI 工具包
            System.setProperty("java.awt.headless", "false");
            Application.launch(App.class, args);
        } catch (Throwable t) {
            // 不向控制台输出，也不弹系统错误框
            t.printStackTrace();
        }
    }
}

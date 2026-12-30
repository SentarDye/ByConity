package com.byconity.assistant.util;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 单实例运行保障：基于 127.0.0.1 回环端口（仅本机、不联网）。
 * 第二个实例启动时会向第一个实例发送唤醒信号并退出。
 */
public final class SingleInstance {

    private static final int BASE_PORT = 42700;
    private ServerSocket server;
    private Thread listener;
    private AtomicBoolean closed = new AtomicBoolean(false);

    private SingleInstance() {
    }

    public static int port() {
        String user = System.getProperty("user.name", "default");
        int hash = Math.abs(user.hashCode() % 1500);
        return BASE_PORT + hash;
    }

    /**
     * @return 已持有单实例令牌时返回实例对象；若已有实例在运行则返回 null。
     */
    public static SingleInstance acquire(Runnable onReactivate) {
        SingleInstance inst = new SingleInstance();
        try {
            inst.server = new ServerSocket(port(), 1, InetAddress.getByName("127.0.0.1"));
        } catch (IOException e) {
            // 端口已占用 -> 通知已有实例显示窗口
            try (Socket s = new Socket("127.0.0.1", port())) {
                s.getOutputStream().write("SHOW".getBytes(StandardCharsets.US_ASCII));
                s.getOutputStream().flush();
            } catch (IOException ignored) {
                // 无法唤醒已有实例时直接退出当前实例
            }
            return null;
        }
        final AtomicBoolean flag = inst.closed;
        inst.listener = new Thread(() -> {
            while (!flag.get()) {
                try (Socket s = inst.server.accept()) {
                    if (onReactivate != null) {
                        javafx.application.Platform.runLater(onReactivate);
                    }
                } catch (IOException e) {
                    if (flag.get()) {
                        break;
                    }
                }
            }
        }, "byconity-single-instance");
        inst.listener.setDaemon(true);
        inst.listener.start();
        return inst;
    }

    public void release() {
        closed.set(true);
        if (server != null) {
            try {
                server.close();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }
}

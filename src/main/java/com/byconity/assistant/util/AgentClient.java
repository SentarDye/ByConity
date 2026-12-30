package com.byconity.assistant.util;

import com.byconity.assistant.model.AppSettings;
import javafx.application.Platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 智能体流式调用客户端（Coze 部署的 /stream_run SSE 接口）。
 * <p>
 * 请求体与官方示例一致：{@code content.query.prompt[]} + {@code type=query} + {@code session_id} + {@code project_id}；
 * 响应为 SSE，{@code data:} 中 JSON 的 {@code type} 可能为 message_start / answer / tool_request /
 * tool_response / message_end / error。answer 片段按 {@code sequence_id} 升序拼接后再回调，
 * 所有回调均在 JavaFX 应用线程触发。
 */
public final class AgentClient {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    private AgentClient() {
    }

    /** 回调（均在 JavaFX 线程触发）。 */
    public interface Callback {
        /** 流式累积文本更新 */
        void onUpdate(String fullText);

        /** 过程状态（例如「正在调用工具…」） */
        void onStatus(String status);

        /** 正常结束 */
        void onDone(String fullText);

        /** 失败（网络错误、鉴权失败、接口报错等） */
        void onError(String message);
    }

    /** 可取消的调用句柄。 */
    public static final class Call {
        private volatile boolean cancelled;
        private volatile InputStream stream;

        public void cancel() {
            cancelled = true;
            InputStream in = stream;
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // ignore
                }
            }
        }

        public boolean isCancelled() {
            return cancelled;
        }

        void attach(InputStream in) {
            this.stream = in;
            if (cancelled) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // ignore
                }
            }
        }
    }

    /**
     * 发起一次流式提问。方法立即返回，网络 IO 在后台线程执行。
     */
    public static Call stream(AppSettings settings, String prompt, Callback cb) {
        Call call = new Call();
        String token = normalizeToken(settings.agentToken);
        if (token.isEmpty()) {
            Platform.runLater(() -> cb.onError("尚未配置智能体 Token，请点击「设置 → 智能体」填写 Access Token 后再提问。"));
            return call;
        }
        if (prompt == null || prompt.isBlank()) {
            Platform.runLater(() -> cb.onError("问题不能为空。"));
            return call;
        }
        Thread worker = new Thread(() -> run(settings, token, prompt.trim(), cb, call), "byconity-agent");
        worker.setDaemon(true);
        worker.start();
        return call;
    }

    private static String normalizeToken(String raw) {
        if (raw == null) {
            return "";
        }
        String t = raw.trim();
        if (t.regionMatches(true, 0, "Bearer ", 0, 7)) {
            t = t.substring(7).trim();
        }
        if ("<YOUR_TOKEN>".equals(t)) {
            return "";
        }
        return t;
    }

    private static void run(AppSettings settings, String token, String prompt, Callback cb, Call call) {
        String url = settings.agentUrl;
        try {
            String body = Json.stringify(buildPayload(settings.agentProjectId, settings.agentSessionId, prompt));
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(45))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status != 200) {
                String errBody = readAll(response.body());
                Platform.runLater(() -> cb.onError(httpErrorMessage(status, errBody)));
                return;
            }
            InputStream in = response.body();
            call.attach(in);
            readSse(in, cb, call);
        } catch (IOException e) {
            if (!call.isCancelled()) {
                Platform.runLater(() -> cb.onError("网络请求失败：" + describe(e)));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (!call.isCancelled()) {
                Platform.runLater(() -> cb.onError("请求被中断。"));
            }
        } catch (IllegalArgumentException e) {
            Platform.runLater(() -> cb.onError("智能体地址无效：" + e.getMessage()));
        } catch (RuntimeException e) {
            if (!call.isCancelled()) {
                Platform.runLater(() -> cb.onError("调用异常：" + describe(e)));
            }
        }
    }

    static Map<String, Object> buildPayload(String projectId, String sessionId, String prompt) {
        Map<String, Object> text = new LinkedHashMap<>();
        text.put("text", prompt);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", "text");
        item.put("content", text);
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("prompt", List.of(item));
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("query", query);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("content", content);
        payload.put("type", "query");
        payload.put("session_id", sessionId);
        payload.put("project_id", projectId);
        return payload;
    }

    private static void readSse(InputStream in, Callback cb, Call call) throws IOException {
        // 按 sequence_id 排序拼接 answer 片段，避免片段乱序导致文字错位
        TreeMap<Long, StringBuilder> chunks = new TreeMap<>();
        long autoSeq = 0;
        boolean failed = false;
        boolean ended = false;
        String currentEvent = "";

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (call.isCancelled()) {
                    return;
                }
                if (line.isEmpty()) {
                    currentEvent = "";
                    continue;
                }
                if (line.startsWith(":")) {
                    continue; // SSE 注释/心跳
                }
                if (line.startsWith("event:")) {
                    currentEvent = line.substring(6).trim();
                    continue;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    ended = true;
                    break;
                }
                Map<String, Object> obj;
                try {
                    Object parsed = Json.parse(data);
                    if (!(parsed instanceof Map<?, ?>)) {
                        continue;
                    }
                    obj = Json.asObject(parsed);
                } catch (IllegalArgumentException e) {
                    continue; // 非 JSON 心跳或噪声，忽略
                }
                String type = Json.str(obj, "type", currentEvent);
                Map<String, Object> content = obj.get("content") instanceof Map<?, ?> m
                        ? Json.asObject(m) : Map.of();

                if ("error".equalsIgnoreCase(type) || "error".equalsIgnoreCase(currentEvent)) {
                    String msg = firstNonBlank(
                            errorText(content.get("error")),
                            Json.str(obj, "msg", ""),
                            Json.str(obj, "message", ""),
                            "智能体执行出错");
                    String finalMsg = msg;
                    Platform.runLater(() -> cb.onError(finalMsg));
                    failed = true;
                    break;
                }
                if ("message_end".equalsIgnoreCase(type)) {
                    String code = "0";
                    String msg = "";
                    if (content.get("message_end") instanceof Map<?, ?> me) {
                        Map<String, Object> end = Json.asObject(me);
                        code = Json.str(end, "code", "0");
                        msg = Json.str(end, "message", "");
                    }
                    if (!"0".equals(code) && !code.isBlank()) {
                        String errMsg = msg.isBlank() ? "智能体执行出错（code " + code + "）" : msg + "（code " + code + "）";
                        Platform.runLater(() -> cb.onError(errMsg));
                        failed = true;
                    }
                    ended = true;
                    break;
                }
                if ("tool_request".equalsIgnoreCase(type)) {
                    Platform.runLater(() -> cb.onStatus("正在调用工具…"));
                    continue;
                }
                if ("tool_response".equalsIgnoreCase(type)) {
                    Platform.runLater(() -> cb.onStatus("正在整理结果…"));
                    continue;
                }
                if ("answer".equalsIgnoreCase(type) || content.get("answer") instanceof String) {
                    Object answer = content.get("answer");
                    if (answer instanceof String s && !s.isEmpty()) {
                        long seq = obj.get("sequence_id") instanceof Number n ? n.longValue() : autoSeq++;
                        chunks.computeIfAbsent(seq, k -> new StringBuilder()).append(s);
                        String full = join(chunks);
                        Platform.runLater(() -> cb.onUpdate(full));
                    }
                }
            }
        }

        if (call.isCancelled() || failed) {
            return;
        }
        String full = join(chunks);
        if (full.isEmpty()) {
            final boolean sawEnd = ended;
            Platform.runLater(() -> cb.onError(sawEnd ? "智能体没有返回内容，请稍后重试。" : "连接已断开，未收到智能体回复。"));
            return;
        }
        Platform.runLater(() -> cb.onDone(full));
    }

    private static String join(TreeMap<Long, StringBuilder> chunks) {
        StringBuilder sb = new StringBuilder();
        for (StringBuilder b : chunks.values()) {
            sb.append(b);
        }
        return sb.toString();
    }

    private static String errorText(Object error) {
        if (error == null) {
            return "";
        }
        if (error instanceof String s) {
            return s;
        }
        if (error instanceof Map<?, ?> m) {
            Map<String, Object> map = Json.asObject(m);
            return firstNonBlank(
                    Json.str(map, "message", ""),
                    Json.str(map, "msg", ""),
                    Json.str(map, "error_message", ""),
                    Json.str(map, "error", ""));
        }
        return String.valueOf(error);
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return "";
    }

    private static String httpErrorMessage(int status, String body) {
        String detail = "";
        try {
            Object parsed = Json.parse(body);
            if (parsed instanceof Map<?, ?> m) {
                Map<String, Object> map = Json.asObject(m);
                detail = firstNonBlank(Json.str(map, "msg", ""), Json.str(map, "message", ""),
                        Json.str(map, "error", ""));
            }
        } catch (RuntimeException ignored) {
            detail = body == null ? "" : body.trim();
        }
        if (detail.length() > 200) {
            detail = detail.substring(0, 200) + "…";
        }
        String prefix;
        if (status == 401 || status == 403) {
            prefix = "Access Token 无效或已过期（HTTP " + status + "），请到「设置 → 智能体」更新 Token";
        } else {
            prefix = "请求失败（HTTP " + status + "）";
        }
        return detail.isBlank() ? prefix : prefix + "：" + detail;
    }

    private static String readAll(InputStream in) {
        try (InputStream s = in) {
            return new String(s.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static String describe(Throwable e) {
        String msg = e.getMessage();
        return msg == null || msg.isBlank() ? e.getClass().getSimpleName() : msg;
    }
}

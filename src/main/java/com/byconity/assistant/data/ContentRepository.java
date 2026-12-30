package com.byconity.assistant.data;

import com.byconity.assistant.model.SqlEntry;
import com.byconity.assistant.util.Json;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从 classpath 加载独立的 ByConity SQL 内容数据文件（JSON），便于维护与离线更新。
 * 支持从本地 data/byconity-sql.json 覆盖内置资源（若存在）。
 */
public final class ContentRepository {

    private static final String RESOURCE = "/data/byconity-sql.json";

    public final String contentVersion;
    public final String docSource;
    public final String docUrl;
    public final String defaultVersionLabel;
    public final Map<String, String> legend;
    public final List<Module> modules = new ArrayList<>();
    public final List<SqlEntry> entries = new ArrayList<>();

    public ContentRepository() {
        Map<String, Object> root = loadRoot();
        this.contentVersion = Json.str(root, "contentVersion", "unknown");
        this.docSource = Json.str(root, "docSource", "");
        this.docUrl = Json.str(root, "docUrl", "");
        this.defaultVersionLabel = Json.str(root, "defaultVersionLabel", "");
        this.legend = new LinkedHashMap<>();
        Object leg = root.get("legend");
        if (leg instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> lm = (Map<String, Object>) leg;
            for (Map.Entry<String, Object> e : lm.entrySet()) {
                legend.put(e.getKey(), String.valueOf(e.getValue()));
            }
        }
        Object mods = root.get("modules");
        if (mods instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?>) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> m = (Map<String, Object>) o;
                    modules.add(new Module(Json.str(m, "id", ""), Json.str(m, "name", ""),
                            Json.str(m, "cn", ""), Json.str(m, "desc", "")));
                }
            }
        }
        Object ents = root.get("entries");
        if (ents instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?>) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> m = (Map<String, Object>) o;
                    entries.add(new SqlEntry(m));
                }
            }
        }
    }

    public SqlEntry byId(String id) {
        for (SqlEntry e : entries) {
            if (e.id.equals(id)) {
                return e;
            }
        }
        return null;
    }

    public List<SqlEntry> byModule(String moduleId) {
        List<SqlEntry> out = new ArrayList<>();
        for (SqlEntry e : entries) {
            if (e.module.equals(moduleId)) {
                out.add(e);
            }
        }
        return out;
    }

    private static Map<String, Object> loadRoot() {
        try (InputStream in = ContentRepository.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("找不到内置内容数据资源: " + RESOURCE);
            }
            return Json.asObject(Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new IllegalStateException("读取内容数据失败", e);
        }
    }

    public record Module(String id, String name, String cn, String desc) {
    }
}

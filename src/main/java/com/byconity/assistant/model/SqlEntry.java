package com.byconity.assistant.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 单个关键词的完整学习条目。 */
public final class SqlEntry {

    public final String id;
    public final String module;
    public final String keyword;
    public final String title;
    public final String summary;
    public final String syntax;
    public final String version;
    public final String status;
    public final String docRef;
    public final List<Param> params = new ArrayList<>();
    public final List<Example> examples = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    public final List<String> errors = new ArrayList<>();

    public SqlEntry(Map<String, Object> json) {
        this.id = str(json, "id", "");
        this.module = str(json, "module", "DDL");
        this.keyword = str(json, "keyword", "");
        this.title = str(json, "title", "");
        this.summary = str(json, "summary", "");
        this.syntax = str(json, "syntax", "");
        this.version = str(json, "version", "");
        this.status = str(json, "status", "verified");
        this.docRef = str(json, "docRef", "");
        readParams(json.get("params"));
        readExamples(json.get("examples"));
        readStrings(json.get("notes"), notes);
        readStrings(json.get("errors"), errors);
    }

    public boolean isPending() {
        return "pending".equals(status);
    }

    public String statusLabel() {
        return isPending() ? "待核对 / 版本差异" : "官方文档已核对";
    }

    /** 覆盖关键词、标题、摘要、语法、参数名、示例、注意事项、常见错误，用于全文检索。 */
    public String searchableText() {
        StringBuilder sb = new StringBuilder();
        sb.append(module).append(' ').append(keyword).append(' ').append(title).append(' ')
                .append(summary).append(' ').append(syntax).append(' ').append(version).append(' ');
        for (Param p : params) {
            sb.append(p.name).append(' ').append(p.desc).append(' ');
        }
        for (Example ex : examples) {
            sb.append(ex.title).append(' ');
            for (Object seg : ex.segments()) {
                if (seg instanceof Map<?, ?> m) {
                    Object text = m.get("s");
                    sb.append(text == null ? "" : text).append(' ');
                }
            }
        }
        for (String n : notes) {
            sb.append(n).append(' ');
        }
        for (String e : errors) {
            sb.append(e).append(' ');
        }
        return sb.toString().toLowerCase(java.util.Locale.ROOT);
    }

    private void readParams(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return;
        }
        for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) m;
                params.add(new Param(str(map, "name", ""), str(map, "desc", "")));
            }
        }
    }

    private void readExamples(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return;
        }
        for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) m;
                examples.add(new Example(str(map, "title", "示例"),
                        objectList(map.get("segments"))));
            }
        }
    }

    private static void readStrings(Object raw, List<String> out) {
        if (!(raw instanceof List<?> list)) {
            return;
        }
        for (Object o : list) {
            if (o != null) {
                String s = String.valueOf(o).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Object> objectList(Object raw) {
        return raw instanceof List<?> l ? (List<Object>) l : List.of();
    }

    private static String str(Map<String, Object> m, String key, String fallback) {
        Object v = m.get(key);
        return v == null ? fallback : String.valueOf(v);
    }

    public record Param(String name, String desc) {
    }

    public record Example(String title, List<Object> segments) {
    }
}

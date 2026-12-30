package com.byconity.assistant.util;

import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * SQL 双色高亮渲染：
 * - fixed：固定 SQL 关键字、必需子句、固定标点 -> 主色
 * - var：库名/表名/列名/表达式/参数/字符串 -> 强调色
 * - comment：注释 -> 弱化色
 * 复制时自动剔除 comment 段，仅复制可执行 SQL。
 */
public final class SqlHighlighter {

    private static final Set<String> KEYWORDS = Set.of(
            "SELECT", "FROM", "WHERE", "PREWHERE", "GROUP", "BY", "HAVING", "ORDER", "LIMIT",
            "OFFSET", "AS", "ON", "USING", "JOIN", "INNER", "LEFT", "RIGHT", "FULL", "CROSS",
            "OUTER", "ANY", "ALL", "ASOF", "GLOBAL", "LOCAL", "UNION", "DISTINCT", "WITH",
            "ARRAY", "SAMPLE", "FINAL", "SETTINGS", "INSERT", "INTO", "TABLE", "VALUES",
            "FORMAT", "INFILE", "CREATE", "DATABASE", "VIEW", "IF", "NOT", "EXISTS", "OR",
            "REPLACE", "ALTER", "ADD", "COLUMN", "MODIFY", "DROP", "RENAME", "CONSTRAINT",
            "CHECK", "REMOVE", "TTL", "TRUNCATE", "ENGINE", "PARTITION", "PRIMARY", "UNIQUE",
            "KEY", "DEFAULT", "COMMENT", "USE", "SHOW", "DESC", "DESCRIBE", "EXPLAIN",
            "SYNTAX", "AST", "SET", "ROLE", "WAREHOUSE", "AND", "NULLS", "FIRST", "LAST",
            "ASC", "ROLLUP", "CUBE", "TOTALS", "INTERVAL", "DAY", "UUID"
    );

    private SqlHighlighter() {
    }

    /** 根据 JSON 中的 segments 构建彩色 TextFlow。 */
    public static TextFlow fromSegments(List<Object> segments) {
        TextFlow flow = new TextFlow();
        flow.getStyleClass().add("sql-flow");
        if (segments == null) {
            return flow;
        }
        for (Object o : segments) {
            if (!(o instanceof Map<?, ?> raw)) {
                continue;
            }
            Map<String, Object> seg = cast(raw);
            String t = String.valueOf(seg.getOrDefault("t", "fixed"));
            String s = String.valueOf(seg.getOrDefault("s", ""));
            Text text = new Text(s);
            text.getStyleClass().add(switch (t) {
                case "var" -> "sql-var";
                case "comment" -> "sql-comment";
                default -> "sql-fixed";
            });
            flow.getChildren().add(text);
        }
        return flow;
    }

    /** 对纯文本 SQL 做基础关键字着色（用于语法预览）。 */
    public static TextFlow fromPlainSql(String sql) {
        TextFlow flow = new TextFlow();
        flow.getStyleClass().add("sql-flow");
        if (sql == null || sql.isEmpty()) {
            return flow;
        }
        StringBuilder token = new StringBuilder();
        for (int i = 0; i <= sql.length(); i++) {
            char c = i < sql.length() ? sql.charAt(i) : ' ';
            boolean word = Character.isLetterOrDigit(c) || c == '_';
            if (word) {
                token.append(c);
            } else {
                if (token.length() > 0) {
                    String w = token.toString();
                    Text t = new Text(w);
                    t.getStyleClass().add(KEYWORDS.contains(w.toUpperCase()) ? "sql-fixed" : "sql-var");
                    flow.getChildren().add(t);
                    token.setLength(0);
                }
                Text p = new Text(String.valueOf(c));
                p.getStyleClass().add("sql-fixed");
                flow.getChildren().add(p);
            }
        }
        return flow;
    }

    /** 拼接可执行 SQL（剔除注释段）。 */
    public static String executableSql(List<Object> segments) {
        StringBuilder sb = new StringBuilder();
        if (segments == null) {
            return "";
        }
        for (Object o : segments) {
            if (o instanceof Map<?, ?> raw) {
                Map<String, Object> seg = cast(raw);
                if (!"comment".equals(String.valueOf(seg.getOrDefault("t", "fixed")))) {
                    sb.append(seg.getOrDefault("s", ""));
                }
            }
        }
        return sb.toString().trim();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Map<?, ?> raw) {
        return (Map<String, Object>) raw;
    }
}

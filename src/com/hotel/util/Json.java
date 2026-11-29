package com.hotel.util;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.temporal.TemporalAccessor;
import java.util.Collection;
import java.util.Map;

/**
 * 极简 JSON 序列化：不依赖第三方库。
 * 支持 null / String / Number / Boolean / 时间类型 / Map / Collection / 数组，
 * 以及“仅含 public 字段”的普通 POJO（反射读取）。
 */
public final class Json {

    private Json() {
    }

    public static String toJson(Object o) {
        StringBuilder sb = new StringBuilder();
        write(sb, o);
        return sb.toString();
    }

    public static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        return b.toString();
    }

    private static void write(StringBuilder sb, Object o) {
        if (o == null) {
            sb.append("null");
        } else if (o instanceof String || o instanceof Character) {
            sb.append('"').append(esc(o.toString())).append('"');
        } else if (o instanceof Number || o instanceof Boolean) {
            sb.append(o.toString());
        } else if (o instanceof TemporalAccessor || o instanceof java.util.Date) {
            sb.append('"').append(o.toString()).append('"');
        } else if (o instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append('"').append(esc(String.valueOf(e.getKey()))).append("\":");
                write(sb, e.getValue());
            }
            sb.append('}');
        } else if (o instanceof Collection) {
            sb.append('[');
            boolean first = true;
            for (Object v : (Collection<?>) o) {
                if (!first) sb.append(',');
                first = false;
                write(sb, v);
            }
            sb.append(']');
        } else if (o.getClass().isArray()) {
            sb.append('[');
            int len = Array.getLength(o);
            for (int i = 0; i < len; i++) {
                if (i > 0) sb.append(',');
                write(sb, Array.get(o, i));
            }
            sb.append(']');
        } else {
            // 普通 POJO：反射读取 public 字段
            sb.append('{');
            boolean first = true;
            for (Field f : o.getClass().getFields()) {
                int mod = f.getModifiers();
                if (Modifier.isStatic(mod) || Modifier.isTransient(mod)) {
                    continue;
                }
                try {
                    Object v = f.get(o);
                    if (!first) sb.append(',');
                    first = false;
                    sb.append('"').append(f.getName()).append("\":");
                    write(sb, v);
                } catch (IllegalAccessException ignored) {
                    // 跳过不可读字段
                }
            }
            sb.append('}');
        }
    }
}

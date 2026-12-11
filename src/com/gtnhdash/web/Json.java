package com.gtnhdash.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON tree + serializer. No external dependencies (GTNH ships Gson, but the tree keeps
 * snapshot building allocation-predictable and avoids reflective surprises on Java 8 targets).
 */
public final class Json {

    private Json() {}

    public static Obj obj() {
        return new Obj();
    }

    public static Arr arr() {
        return new Arr();
    }

    public static final class Obj {

        private final Map<String, Object> map = new LinkedHashMap<String, Object>(16);

        public Obj put(String key, Object value) {
            map.put(key, value);
            return this;
        }

        public Obj put(String key, String value) {
            map.put(key, value);
            return this;
        }

        public Obj put(String key, long value) {
            map.put(key, Long.valueOf(value));
            return this;
        }

        public Obj put(String key, int value) {
            map.put(key, Integer.valueOf(value));
            return this;
        }

        public Obj put(String key, double value) {
            map.put(key, Double.valueOf(value));
            return this;
        }

        public Obj put(String key, boolean value) {
            map.put(key, Boolean.valueOf(value));
            return this;
        }

        public Obj putNull(String key) {
            map.put(key, null);
            return this;
        }

        public Map<String, Object> raw() {
            return map;
        }
    }

    public static final class Arr {

        private final List<Object> list = new ArrayList<Object>(16);

        public Arr add(Object value) {
            list.add(value);
            return this;
        }

        public Arr add(String value) {
            list.add(value);
            return this;
        }

        public Arr add(long value) {
            list.add(Long.valueOf(value));
            return this;
        }

        public Arr add(double value) {
            list.add(Double.valueOf(value));
            return this;
        }

        public int size() {
            return list.size();
        }
    }

    public static String write(Object node) {
        StringBuilder sb = new StringBuilder(8192);
        append(sb, node);
        return sb.toString();
    }

    public static byte[] bytes(Object node) {
        return write(node).getBytes(java.nio.charset.Charset.forName("UTF-8"));
    }

    @SuppressWarnings("unchecked")
    private static void append(StringBuilder sb, Object node) {
        if (node == null) {
            sb.append("null");
        } else if (node instanceof Obj) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : ((Obj) node).map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(sb, e.getKey());
                sb.append(':');
                append(sb, e.getValue());
            }
            sb.append('}');
        } else if (node instanceof Arr) {
            sb.append('[');
            boolean first = true;
            for (Object o : ((Arr) node).list) {
                if (!first) sb.append(',');
                first = false;
                append(sb, o);
            }
            sb.append(']');
        } else if (node instanceof String) {
            quote(sb, (String) node);
        } else if (node instanceof Double || node instanceof Float) {
            double d = ((Number) node).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) sb.append("null");
            else if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append(Long.toString((long) d));
            else sb.append(Double.toString(d));
        } else if (node instanceof Number) {
            sb.append(node.toString());
        } else if (node instanceof Boolean) {
            sb.append(((Boolean) node).booleanValue() ? "true" : "false");
        } else if (node instanceof Map) {
            append(sb, wrapMap((Map<String, Object>) node));
        } else {
            quote(sb, String.valueOf(node));
        }
    }

    private static Obj wrapMap(Map<String, Object> map) {
        Obj o = new Obj();
        o.map.putAll(map);
        return o;
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                default:
                    if (c < 0x20 || c == 0x2028 || c == 0x2029) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }
}

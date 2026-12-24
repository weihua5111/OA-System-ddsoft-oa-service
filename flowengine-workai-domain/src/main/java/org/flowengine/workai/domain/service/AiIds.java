package org.flowengine.workai.domain.service;

/**
 * 雪花 ID 生成器（极简实现）：41 位毫秒时间戳 + 10 位节点 + 12 位序列。
 * 节点号可用环境变量 WORKAI_NODE_ID 覆盖（0~1023），默认取进程号低位。
 */
public final class AiIds {

    private static final long EPOCH = 1767225600000L; // 2026-01-01T00:00:00Z
    private static final long NODE = resolveNode();
    private static long lastMillis = -1L;
    private static int sequence;

    private AiIds() {
    }

    public static synchronized long next() {
        long now = System.currentTimeMillis();
        if (now < lastMillis) {
            now = lastMillis;
        }
        if (now == lastMillis) {
            sequence = (sequence + 1) & 0xFFF;
            if (sequence == 0) {
                now = waitNextMillis(now);
            }
        } else {
            sequence = 0;
        }
        lastMillis = now;
        return ((now - EPOCH) << 22) | (NODE << 12) | sequence;
    }

    private static long waitNextMillis(long now) {
        long t = System.currentTimeMillis();
        while (t <= now) {
            t = System.currentTimeMillis();
        }
        return t;
    }

    /** 宽松解析长整型（用于 JSON 中的字符串 id / 角色 id） */
    public static Long parseLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty() || "null".equals(s)) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long resolveNode() {
        String env = System.getenv("WORKAI_NODE_ID");
        if (env != null && env.matches("\\d{1,4}")) {
            return Long.parseLong(env) & 0x3FF;
        }
        return ProcessHandle.current().pid() & 0x3FF;
    }
}
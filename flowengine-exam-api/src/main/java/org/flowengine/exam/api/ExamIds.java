package org.flowengine.exam.api;

import java.util.ArrayList;
import java.util.List;

/**
 * 考试管理 ID 安全解析工具（19 位雪花 ID 超 JS 安全整数，路径参数一律 String 接收再转 Long）。
 */
final class ExamIds {

    private ExamIds() {
    }

    static Long parse(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static List<Long> parseList(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        List<Long> out = new ArrayList<>();
        for (String s : ids.split(",")) {
            Long v = parse(s);
            if (v != null) {
                out.add(v);
            }
        }
        return out;
    }
}
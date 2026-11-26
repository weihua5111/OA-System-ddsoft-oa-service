package org.flowengine.pm.api;

import java.util.ArrayList;
import java.util.List;

/**
 * 雪花 ID 安全解析（20261127-chenweihua）
 * <p>
 * 19 位雪花 ID 超 JS 安全整数，路径参数一律 String 接收再转 Long。
 * 模块内全部 Controller 共用，不各自持有私有解析方法。
 */
public final class PmIds {

    private PmIds() {
    }

    public static Long parse(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 逗号分隔批量解析，跳过非法项 */
    public static List<Long> parseList(String ids) {
        List<Long> out = new ArrayList<>();
        if (ids == null || ids.isBlank()) {
            return out;
        }
        for (String part : ids.split(",")) {
            Long id = parse(part);
            if (id != null) {
                out.add(id);
            }
        }
        return out;
    }
}
package org.flowengine.audit.application.ai;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计 AI 能力公共工具：入参解析、JSON Schema 生成、权限校验、操作人解析与统一输出结构。
 *
 * <p>工具元数据（编码/名称/描述/Schema）以 Java Bean 为准，数据库只存启停与审批策略；
 * 写操作一律落到审计应用服务，由其 {@code @Transactional} 与 {@code AuditOpLogger} 保证留痕。
 */
final class AuditAiSupport {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 由运行装配注入；缺失时退化为当前 Sa-Token 上下文校验。 */
    private static volatile AuditAiIdentityResolver identityResolver;

    private AuditAiSupport() {
    }

    static void bindIdentityResolver(AuditAiIdentityResolver resolver) {
        identityResolver = resolver;
    }

    record Param(String name, String type, String description, boolean required) {
    }

    static Param req(String name, String type, String description) {
        return new Param(name, type, description, true);
    }

    static Param opt(String name, String type, String description) {
        return new Param(name, type, description, false);
    }

    static String schema(Param... params) {
        StringBuilder props = new StringBuilder();
        List<String> required = new ArrayList<>();
        for (Param p : params) {
            if (props.length() > 0) {
                props.append(',');
            }
            props.append('"').append(esc(p.name())).append("\":{\"type\":\"").append(esc(p.type()))
                    .append("\",\"description\":\"").append(esc(p.description())).append("\"}");
            if (p.required()) {
                required.add("\"" + esc(p.name()) + "\"");
            }
        }
        return "{\"type\":\"object\",\"properties\":{" + props + "},\"required\":[" + String.join(",", required) + "]}";
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    static String str(Map<String, Object> args, String key, boolean required, int max) {
        Object v = args == null ? null : args.get(key);
        String s = v == null ? "" : String.valueOf(v).trim();
        if (required && s.isEmpty()) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        if (s.length() > max) {
            throw new IllegalArgumentException(key + " 长度不能超过 " + max);
        }
        return s;
    }

    static Integer optInt(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            return null;
        }
        if (v instanceof Number num) {
            return num.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " 必须是整数");
        }
    }

    static int requiredInt(Map<String, Object> args, String key, int min, int max) {
        Integer v = optInt(args, key);
        if (v == null) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        if (v < min || v > max) {
            throw new IllegalArgumentException(key + " 取值范围为 " + min + "~" + max);
        }
        return v;
    }

    static int pageNum(Map<String, Object> args) {
        Integer v = optInt(args, "pageNum");
        return v == null ? 1 : Math.max(1, Math.min(v, 10000));
    }

    static int pageSize(Map<String, Object> args, int def, int max) {
        Integer v = optInt(args, "pageSize");
        int n = v == null ? def : v;
        return Math.max(1, Math.min(n, max));
    }

    /**
     * 与审计控制器 {@code @SaCheckPermission} 同口径的权限校验。
     *
     * <p>管理端试调用 / 超级管理员 / 嵌入态管理员直接放行；普通用户优先按能力上下文里的
     * 用户 ID 解析菜单权限（嵌入态、审批代执行线程无 Sa-Token 上下文），解析器缺失时
     * 退化为当前 Sa-Token 权限码判定。工具 ACL 已由能力执行器按申请人校验，这里再做
     * 一次业务权限兜底，失败一律拒绝。
     */
    static void requirePermission(CapabilityContext ctx, String permission) {
        if (ctx != null && ctx.admin()) {
            return;
        }
        Long userId = ctx == null ? null : ctx.userId();
        if (userId != null && LoginHelper.isSuperAdmin(userId)) {
            return;
        }
        AuditAiIdentityResolver resolver = identityResolver;
        if (resolver != null && userId != null) {
            try {
                if (resolver.hasPermission(userId, permission)) {
                    return;
                }
            } catch (Exception ignored) {
                // 解析失败时继续尝试当前登录上下文
            }
        }
        try {
            if (LoginHelper.isLogin() && userId != null && userId.equals(LoginHelper.getUserId())
                    && StpUtil.hasPermission(permission)) {
                return;
            }
        } catch (Exception ignored) {
            // 未登录或上下文缺失时按无权限处理
        }
        throw new SecurityException("当前用户缺少审计权限：" + permission);
    }

    /** 操作人名称：优先当前登录用户名，其次按能力上下文用户 ID 解析账号，最后退化为申请人 ID 标识。 */
    static String actor(CapabilityContext ctx) {
        if (ctx == null || ctx.userId() == null) {
            return "system";
        }
        try {
            Long current = LoginHelper.getUserId();
            if (ctx.userId().equals(current)) {
                String username = LoginHelper.getUsername();
                if (username != null && !username.isBlank()) {
                    return username;
                }
            }
        } catch (Exception ignored) {
            // 忽略上下文异常，继续按用户 ID 解析
        }
        AuditAiIdentityResolver resolver = identityResolver;
        if (resolver != null) {
            try {
                String username = resolver.username(ctx.userId());
                if (username != null && !username.isBlank()) {
                    return username;
                }
            } catch (Exception ignored) {
                // 解析失败退化为 ID 标识
            }
        }
        return "ai:" + ctx.userId();
    }

    static String fmt(LocalDateTime t) {
        return t == null ? null : DT.format(t);
    }

    static String fmt(LocalDate d) {
        return d == null ? null : d.toString();
    }

    static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    static Map<String, Object> page(String listKey, long total, int pageNum, int pageSize,
                                    List<Map<String, Object>> rows) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("pageNum", pageNum);
        out.put("pageSize", pageSize);
        out.put("returned", rows.size());
        out.put(listKey, rows);
        return out;
    }

    static List<Map<String, Object>> listMap(List<Map<String, Object>> rows, int limit) {
        if (rows == null) {
            return List.of();
        }
        return rows.size() <= limit ? rows : new ArrayList<>(rows.subList(0, limit));
    }
}
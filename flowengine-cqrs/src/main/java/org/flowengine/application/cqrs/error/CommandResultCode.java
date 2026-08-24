package org.flowengine.application.cqrs.error;

import lombok.Getter;

import java.util.Arrays;
import java.util.Objects;

/**
 * CQRS 统一错误码
 * <p>
 * 设计原则：
 * <ul>
 *   <li><b>标准化</b>：错误码采用 5 段式分类，便于识别问题来源</li>
 *   <li><b>稳定</b>：错误码一旦发布不可变更，仅可新增</li>
 *   <li><b>可枚举</b>：所有错误码必须在本枚举中定义</li>
 *   <li><b>可分类</b>：按 {@link Category} 维度聚合，便于监控告警</li>
 * </ul>
 * <p>
 * 错误码格式：{@code CQ-<CATEGORY>-<NNNN>}
 * <ul>
 *   <li>CQ - CQRS 模块前缀</li>
 *   <li>CATEGORY - 分类码（3 位字符）</li>
 *   <li>NNNN - 序号（4 位数字）</li>
 * </ul>
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Getter
public enum CommandResultCode {

    // ==================== 成功 ====================
    /** 操作成功 */
    SUCCESS("CQ-S-0000", "操作成功", Category.SUCCESS, Severity.INFO),

    // ==================== 客户端错误 (4xxx) ====================
    /** 命令对象为 null */
    CMD_NULL("CQ-C-4001", "命令对象不能为空", Category.CLIENT, Severity.WARN),
    /** 命令类型不正确（非 ICommand） */
    CMD_TYPE_INVALID("CQ-C-4002", "命令类型不正确", Category.CLIENT, Severity.WARN),
    /** 命令未注册 */
    CMD_NOT_REGISTERED("CQ-C-4003", "未注册的命令类型", Category.CLIENT, Severity.WARN),
    /** 命令参数校验失败 */
    CMD_INVALID_ARG("CQ-C-4004", "命令参数非法", Category.CLIENT, Severity.WARN),
    /** 命令 ID 缺失 */
    CMD_ID_MISSING("CQ-C-4005", "命令 ID 不能为空", Category.CLIENT, Severity.WARN),
    /** 命令处理器返回 null */
    CMD_NULL_RESULT("CQ-C-4006", "命令处理器返回 null", Category.SYSTEM, Severity.ERROR),

    // ==================== 查询客户端错误 ====================
    QUERY_NULL("CQ-C-4101", "查询对象不能为空", Category.CLIENT, Severity.WARN),
    QUERY_TYPE_INVALID("CQ-C-4102", "查询类型不正确", Category.CLIENT, Severity.WARN),
    QUERY_NOT_REGISTERED("CQ-C-4103", "未注册的查询类型", Category.CLIENT, Severity.WARN),

    // ==================== 业务错误 (5xxx) ====================
    /** 业务校验异常 */
    CMD_BUSINESS_ERROR("CQ-B-5001", "业务处理异常", Category.BUSINESS, Severity.WARN),
    /** 业务规则违反（如：用户名重复、不能删除根部门） */
    CMD_BUSINESS_RULE_VIOLATION("CQ-B-5002", "业务规则违反", Category.BUSINESS, Severity.WARN),
    /** 业务资源不存在 */
    CMD_RESOURCE_NOT_FOUND("CQ-B-5003", "资源不存在", Category.BUSINESS, Severity.WARN),
    /** 业务资源冲突 */
    CMD_RESOURCE_CONFLICT("CQ-B-5004", "资源冲突", Category.BUSINESS, Severity.WARN),
    /** 业务权限不足 */
    CMD_PERMISSION_DENIED("CQ-B-5005", "权限不足", Category.BUSINESS, Severity.WARN),
    /** 幂等命中（重复请求） */
    CMD_IDEMPOTENT_HIT("CQ-B-5006", "幂等命中（操作已完成）", Category.BUSINESS, Severity.INFO),

    // ==================== 系统错误 (9xxx) ====================
    /** 系统异常（兜底） */
    CMD_SYSTEM_ERROR("CQ-S-9001", "系统异常，请稍后重试", Category.SYSTEM, Severity.ERROR),
    /** 数据库异常 */
    CMD_DATABASE_ERROR("CQ-S-9002", "数据库操作失败", Category.SYSTEM, Severity.ERROR),
    /** 缓存异常 */
    CMD_CACHE_ERROR("CQ-S-9003", "缓存操作失败", Category.SYSTEM, Severity.WARN),
    /** 远程调用异常 */
    CMD_REMOTE_ERROR("CQ-S-9004", "远程调用失败", Category.SYSTEM, Severity.ERROR),
    /** 重复键冲突（乐观锁/唯一约束） */
    CMD_DUPLICATE_KEY("CQ-S-9005", "数据重复或并发冲突", Category.SYSTEM, Severity.WARN),
    /** 超时 */
    CMD_TIMEOUT("CQ-S-9006", "操作超时", Category.SYSTEM, Severity.ERROR),
    /** 熔断 */
    CMD_CIRCUIT_BROKEN("CQ-S-9007", "服务熔断中，请稍后重试", Category.SYSTEM, Severity.WARN),
    /** 限流 */
    CMD_RATE_LIMITED("CQ-S-9008", "请求过于频繁，请稍后重试", Category.SYSTEM, Severity.WARN),

    // ==================== 配置错误 (8xxx) ====================
    /** 配置缺失 */
    CMD_CONFIG_MISSING("CQ-F-8001", "配置缺失", Category.CONFIG, Severity.ERROR),
    /** 拦截器错误 */
    CMD_INTERCEPTOR_ERROR("CQ-F-8002", "拦截器执行失败", Category.CONFIG, Severity.ERROR),

    ;

    /**
     * 错误码分类
     */
    public enum Category {
        /** 成功 */
        SUCCESS,
        /** 客户端错误（参数非法） */
        CLIENT,
        /** 业务错误 */
        BUSINESS,
        /** 系统错误 */
        SYSTEM,
        /** 配置错误 */
        CONFIG
    }

    /**
     * 严重级别（用于日志/告警/重试决策）
     */
    public enum Severity {
        /** 信息 */
        INFO,
        /** 警告 */
        WARN,
        /** 错误 */
        ERROR
    }

    private final String code;
    private final String defaultMessage;
    private final Category category;
    private final Severity severity;

    CommandResultCode(String code, String defaultMessage, Category category, Severity severity) {
        this.code = code;
        this.defaultMessage = defaultMessage;
        this.category = category;
        this.severity = severity;
    }

    /**
     * 是否可重试
     */
    public boolean isRetryable() {
        return this == CMD_SYSTEM_ERROR
                || this == CMD_DATABASE_ERROR
                || this == CMD_TIMEOUT
                || this == CMD_REMOTE_ERROR;
    }

    /**
     * 是否业务错误（不计入系统告警）
     */
    public boolean isBusiness() {
        return this.category == Category.BUSINESS;
    }

    /**
     * 是否客户端错误（用户应该看到具体原因）
     */
    public boolean isClient() {
        return this.category == Category.CLIENT;
    }

    /**
     * 是否系统错误（需要告警）
     */
    public boolean isSystem() {
        return this.category == Category.SYSTEM;
    }

    /**
     * 根据错误码字符串查找枚举（用于解析 Handler 返回的错误码）
     *
     * @param code 错误码字符串（如 "CMD_BUSINESS_ERROR"）
     * @return 对应的枚举值，找不到返回 null
     */
    public static CommandResultCode fromCode(String code) {
        if (code == null || code.isEmpty()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(c -> Objects.equals(c.code, code) || Objects.equals(c.name(), code))
                .findFirst()
                .orElse(null);
    }

    /**
     * 是否匹配指定错误码（兼容新旧两种编码）
     */
    public static boolean matches(ICommandResultLike result, String... candidates) {
        if (result == null || result.getErrorCode() == null) {
            return false;
        }
        String actual = result.getErrorCode();
        for (String candidate : candidates) {
            if (candidate.equals(actual)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 内部接口：避免依赖 ICommandResult（领域层）
     */
    public interface ICommandResultLike {
        String getErrorCode();
    }
}

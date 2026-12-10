package org.flowengine.common.core.exception;

/**
 * 统一错误码契约（ADR-0007 §2）。
 *
 * <p>为什么只有 getCode/getMessage，没有 ADR Decision 段里写的 getHttpStatus：
 * 同一份 ADR 的 Trade-offs 段已明确「放弃 HTTP 状态码直接映射……
 * 统一使用 200 + 业务错误码，由 Result.code 字段区分错误类型」，
 * 本仓 GlobalExceptionHandler 与各域 advice 的实际口径也是 HTTP 200 + body code。
 * 接口若带 getHttpStatus，会迫使每个枚举为上百个码逐一臆造 HTTP 语义，
 * 且与已选定的取舍矛盾。故按共同子集定义，偏离点在此记录。
 *
 * <p>为什么需要这个接口：此前三套错误码各自为政、形态互不相同——
 * ImErrorCode 是常量类（IM_1001 形式）、WaErrorCode 是裸枚举（无 code/message）、
 * WorkflowErrorCode 是 (code,message) 数字码枚举。没有共同契约，
 * 前端无法统一分支消费，监控也无法按错误码聚合。
 *
 * <p>本接口先由已有 getCode/getMessage 的 WorkflowErrorCode 实现（零行为变更）。
 * ImErrorCode 与 WaErrorCode 形态不同，收敛需改其 API，属后续独立任务，
 * 不在本次强行改造以免留下半成品。
 */
public interface ErrorCode {

    /** 错误码，供前端分支消费与监控聚合；文案可改，码不可改。 */
    String getCode();

    /** 默认错误文案。 */
    String getMessage();
}

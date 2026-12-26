package org.flowengine.workai.domain.port;

import java.util.Map;

/**
 * Prompt/Skill 运行时解析端口（D1-12-02）：按 code 解析已评测通过并处于
 * ACTIVE/GRAY 的版本，由 system 模块的适配器委托
 * {@code PromptSkillActionService} 实现，AI 运行时不再硬编码系统提示词。
 *
 * <p>实现方应在解析成功时把 version / checksum 写入可追踪记录；无已发布版本、
 * 解析器未装配或解析失败时返回 {@code null} 或抛出运行时异常，由调用方回落到
 * 原有默认提示词并如实标注「回落」。
 *
 * <p>{@code tenantId} 为空时由适配器使用当前租户上下文解析；无租户上下文时
 * 视为不可用并回落。
 */
public interface PromptResolvePort {

    /**
     * @param tenantId  租户 ID，可为空（为空时使用当前线程租户上下文）
     * @param code      Prompt/Skill 注册编码
     * @param bucketKey 灰度分桶键（应稳定，例如用户+智能体），决定 0..99 桶位
     * @return 解析结果：code, kind, version, content, checksum, source, trafficPercent,
     *         bucket, evalStatus, resolved, fallback, traceId；未发布/不可用时返回 null
     */
    Map<String, Object> resolve(String tenantId, String code, String bucketKey);
}

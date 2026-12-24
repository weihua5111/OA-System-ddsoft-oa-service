package org.flowengine.workai.domain.port;

import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;

/**
 * 业务能力（AI 工具）SPI。实现类为 Spring Bean，启动时由注册表收集；
 * 元数据以代码为准，数据库只保存启停与审批策略。
 */
public interface WaCapabilityHandler {

    /** 全局唯一编码，作为模型 function name（仅字母数字下划线点，≤64） */
    String code();

    String name();

    String description();

    /** 业务域，如 流程/组织/消息 */
    String category();

    /** READ / WRITE / DANGEROUS */
    String sideEffect();

    /** JSON Schema（object）字符串 */
    String parametersSchema();

    /** 执行并返回可 JSON 序列化的结果；抛出异常由执行器统一记为失败 */
    Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args);
}
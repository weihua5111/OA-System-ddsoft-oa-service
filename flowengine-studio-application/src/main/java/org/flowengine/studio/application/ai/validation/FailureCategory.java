package org.flowengine.studio.application.ai.validation;

import java.util.Locale;

/**
 * STUDIO-AI-11：AI 生成输出校验/修复失败的分类。
 * <p>
 * 分类用于指标埋点、SSE error 事件与上游编排器的失败归类；每条 {@link StudioAiValidationIssue}
 * 都带一个分类。20261227-chenweihua
 */
public enum FailureCategory {
    /** 模型输出结构非法（非对象、缺少 nodes 等）。 */
    MODEL_OUTPUT_INVALID,
    /** 字段结构不符合 UI Document v2 / 节点协议。 */
    SCHEMA_VIOLATION,
    /** 节点 type 不在 Catalog 或不可生成。 */
    UNKNOWN_TYPE,
    /** props 类型/未知字段/范围错误。 */
    PROP_TYPE,
    /** props 枚举 options 不匹配。 */
    PROP_ENUM,
    /** props 必填缺失。 */
    PROP_REQUIRED,
    /** id/parentId/dataSources/variables/actions 引用不完整或重复。 */
    REFERENCE_INVALID,
    /** 节点父子层级存在环。 */
    GRAPH_CYCLE,
    /** 坐标/尺寸非有限、为负或宽高非正。 */
    GEOMETRY_INVALID,
    /** 节点数/深度/文案长度等上限超限。 */
    LIMIT_EXCEEDED,
    /** URL 不在安全白名单内。 */
    UNSAFE_URL,
    /** 检测到脚本/HTML/事件属性/动态函数注入。 */
    SCRIPT_INJECTION,
    /** ECharts option 未通过安全白名单。 */
    CHART_OPTION_UNSAFE,
    /** autoLayout 归一化提示或布局越界。 */
    LAYOUT_CONFLICT,
    /** 可确定计算的质量阻断项（空内容/对比度等）。 */
    QUALITY_BLOCKING,
    /** 修复轮超过上限（≤2）仍无法通过校验。 */
    REPAIR_EXHAUSTED;

    /** 按错误码归类（外部错误码可按此映射，未登记的按 MODEL_OUTPUT_INVALID）。 */
    public static FailureCategory fromCode(String code) {
        if (code == null || code.isBlank()) {
            return MODEL_OUTPUT_INVALID;
        }
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "INVALID_DOCUMENT", "NODE_NOT_OBJECT", "NODES_REQUIRED" -> MODEL_OUTPUT_INVALID;
            case "UNKNOWN_TYPE", "TYPE_NOT_GENERATABLE" -> UNKNOWN_TYPE;
            case "PROP_TYPE", "PROP_TYPE_MISMATCH", "PROP_UNKNOWN", "PROP_UNKNOWN_STRIPPED",
                    "PROP_VALUE_RANGE", "PROPS_INVALID" -> PROP_TYPE;
            case "PROP_ENUM", "PROP_ENUM_INVALID" -> PROP_ENUM;
            case "PROP_REQUIRED", "PROP_REQUIRED_MISSING" -> PROP_REQUIRED;
            case "DUPLICATE_NODE_ID", "DUPLICATE_DATASOURCE_ID", "DUPLICATE_VARIABLE_ID",
                    "DUPLICATE_VARIABLE_NAME", "DUPLICATE_EVENT_ID", "DUPLICATE_ACTION_ID",
                    "DANGLING_PARENT_ID", "SELF_PARENT_ID", "PARENT_ID_INVALID",
                    "DANGLING_DATASOURCE_REF", "DANGLING_VARIABLE_REF", "DANGLING_NODE_REF",
                    "NODE_DROPPED_PARENT_INVALID" -> REFERENCE_INVALID;
            case "PARENT_CYCLE" -> GRAPH_CYCLE;
            case "GEOMETRY_INVALID" -> GEOMETRY_INVALID;
            case "NODE_COUNT_EXCEEDED", "TREE_DEPTH_EXCEEDED", "TEXT_TOO_LONG", "NAME_TOO_LONG" -> LIMIT_EXCEEDED;
            case "UNSAFE_URL" -> UNSAFE_URL;
            case "SCRIPT_INJECTION" -> SCRIPT_INJECTION;
            case "CHART_OPTION_UNSAFE" -> CHART_OPTION_UNSAFE;
            case "AUTO_LAYOUT_CHILD_XY_STRIPPED", "LAYOUT_OUT_OF_BOUNDS", "LAYOUT_CONFLICT" -> LAYOUT_CONFLICT;
            case "EMPTY_DOCUMENT", "EMPTY_REQUIRED_CONTENT", "CONTRAST_BLOCKING" -> QUALITY_BLOCKING;
            case "REPAIR_ROUNDS_EXCEEDED", "REPAIR_PROPOSAL_UNAVAILABLE" -> REPAIR_EXHAUSTED;
            default -> MODEL_OUTPUT_INVALID;
        };
    }
}

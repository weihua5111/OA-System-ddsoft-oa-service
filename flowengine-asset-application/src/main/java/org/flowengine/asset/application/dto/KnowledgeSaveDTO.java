package org.flowengine.asset.application.dto;

/** 故障知识条目；引用计数与评分共同决定推荐排序；record 只做入参，不带业务行为。 */
public record KnowledgeSaveDTO(String title, String faultCode, String faultDesc, String category, String cause, String solution, String spareParts, String laborMinutes, String score, String sourceWoNo, String remark) {
}

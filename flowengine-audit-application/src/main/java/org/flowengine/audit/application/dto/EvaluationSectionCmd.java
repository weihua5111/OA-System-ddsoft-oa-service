package org.flowengine.audit.application.dto;

/**
 * 评价章节保存入参（签发前可编辑，签发后只读）。
 */
public record EvaluationSectionCmd(
        String id,
        String reportId,
        Integer sectionNo,
        String title,
        String content,
        String dataBlockJson,
        Integer sort) {
}

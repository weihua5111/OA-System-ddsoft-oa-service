package org.flowengine.oaproject.task.application.dto;

/**
 * 文件版本新增入参（B-P3-05）
 *
 * @param createTaskId  任务ID
 * @param attachmentId  关联附件ID（可空）
 * @param fileName      文件名
 * @param fileUrl       文件URL
 * @param fileSize      文件大小
 * @param fileType      文件类型
 * @param contentHash  内容摘要
 * @author 陈伟华
 * @since JDK 25
 */
// 注意：record 组件名不能为 hashCode（与 Object.hashCode() 冲突），故命名为 contentHash
public record OaTaskFileVersionCreateDTO(
        Long createTaskId,
        Long attachmentId,
        String fileName,
        String fileUrl,
        Long fileSize,
        String fileType,
        String contentHash
) {
}
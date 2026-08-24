package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 文件版本视图（B-P3-05）
 *
 * @param id          版本ID
 * @param taskId      任务ID
 * @param attachmentId 附件ID
 * @param versionNo   版本号
 * @param fileName    文件名
 * @param fileUrl     文件URL
 * @param fileSize    文件大小
 * @param fileType    文件类型
 * @param contentHash  内容摘要
 * @author 陈伟华
 * @since JDK 25
 */
// 注意：record 组件名不能为 hashCode（与 Object.hashCode() 冲突），故命名为 contentHash
public record OaTaskFileVersionVO(
        Long id,
        Long taskId,
        Long attachmentId,
        Integer versionNo,
        String fileName,
        String fileUrl,
        Long fileSize,
        String fileType,
        String contentHash,
        Long uploadBy,
        LocalDateTime uploadTime
) {
}
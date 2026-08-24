package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.Min;

import java.time.LocalDateTime;

/**
 * 协同任务查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskQueryDTO(
        @Min(1) Integer pageNo,
        @Min(1) Integer pageSize,
        String keyword,
        Integer status,
        Integer priority,
        Long projectId,
        Long ownerId,
        Long creatorId,
        LocalDateTime dueStart,
        LocalDateTime dueEnd,
        String tag
) {

    /** 兼容旧调用：无分页参数时返回默认第 1 页 */
    public int pageNoValue() {
        return pageNo == null ? 1 : pageNo;
    }

    /** 兼容旧调用：无分页参数时返回默认每页 20 条 */
    public int pageSizeValue() {
        return pageSize == null ? 20 : pageSize;
    }
}
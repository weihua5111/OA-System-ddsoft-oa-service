package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.Min;

import java.time.LocalDateTime;

/**
 * 协同任务查询 DTO
 *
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
        String tag,
        // P1-10：原 toQuery 丢弃的筛选条件补齐（仅逾期/仅阻塞/风险/类型/父任务）
        Boolean overdueOnly,
        Boolean blockedOnly,
        Boolean riskOnly,
        String type,
        Long parentId,
        // 排序：字段白名单校验在 Service 层，防注入
        String orderBy,
        String orderDir,
        // 任务与模块的关系——按「关联业务类型 + 业务 ID」查询，
        // 供客户 / 项目 / 合同等模块的任务面板按同一张总表取数；source 用于区分来源模块。
        String bizType,
        Long bizId,
        String source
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
package org.flowengine.workflow.application.model.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程模型操作日志查询条件
 */
@Data
public class ModelOpLogQueryDTO {

    /** 关键字（搜索模型名称/Key/操作人） */
    private String keyword;

    /** 操作类型 */
    private String operation;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 页码 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 20;
}

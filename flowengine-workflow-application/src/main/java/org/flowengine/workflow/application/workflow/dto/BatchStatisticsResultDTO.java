package org.flowengine.workflow.application.workflow.dto;

import lombok.Data;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 流程实例批量统计结果DTO
 * 用于批量查询多个用户或部门的统计数据
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class BatchStatisticsResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 批量统计结果列表
     */
    private List<ProcessInstanceStatisticsDTO> statisticsList;

    /**
     * 总数统计（所有查询对象的汇总）
     */
    private Summary summary;

    /**
     * 统计耗时（毫秒）
     */
    private Long elapsedMs;

    /**
     * 是否来自缓存
     */
    private Boolean fromCache;

    @Data
    public static class Summary {
        /**
         * 待办总数
         */
        private Long totalTodoCount;

        /**
         * 已办总数
         */
        private Long totalDoneCount;

        /**
         * 发起总数
         */
        private Long totalMyStartCount;

        /**
         * 进行中总数
         */
        private Long totalRunningCount;

        /**
         * 已完成总数
         */
        private Long totalCompletedCount;
    }
}

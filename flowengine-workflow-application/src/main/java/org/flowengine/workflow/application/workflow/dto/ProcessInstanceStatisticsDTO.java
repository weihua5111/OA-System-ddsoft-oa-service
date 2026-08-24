package org.flowengine.workflow.application.workflow.dto;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;

/**
 * 流程实例统计信息DTO
 * 用于返回实例数量统计结果
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@AutoMapper(target = InstInfoPO.class)
public class ProcessInstanceStatisticsDTO {

    /**
     * 待办数量（需要当前用户处理的）
     */
    private Long todoCount;

    /**
     * 已办数量（当前用户已处理的）
     */
    private Long doneCount;

    /**
     * 我发起的数量
     */
    private Long myStartCount;

    /**
     * 进行中数量
     */
    private Long runningCount;

    /**
     * 已完成数量
     */
    private Long completedCount;

    /**
     * 已终止数量
     */
    private Long terminatedCount;

    /**
     * 已撤回数量
     */
    private Long withdrawnCount;

    /**
     * 总计
     */
    private Long totalCount;

    /**
     * 统计时间戳
     */
    private Long timestamp;

    /**
     * 用户ID（如按用户统计）
     */
    private String userId;

    /**
     * 部门ID（如按部门统计）
     */
    private String deptId;

    /**
     * 小组ID（用于分组统计）
     */
    private String groupId;

    /**
     * 小组名称
     */
    private String groupName;

    /**
     * 是否来自缓存
     */
    private Boolean fromCache;

    /**
     * 缓存时间
     */
    private Long cacheTime;
}

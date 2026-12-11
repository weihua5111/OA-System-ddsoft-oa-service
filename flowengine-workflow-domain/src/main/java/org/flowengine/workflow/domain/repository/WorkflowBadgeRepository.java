package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.WorkflowBadge;

import java.util.List;

/**
 * 角标仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_badge 表的读写，应用层通过此接口管理角标，不直接依赖 Mapper/PO。
 *
 */
public interface WorkflowBadgeRepository {

    /**
     * 根据流程定义 ID 查询角标（仅取一条）
     *
     * @param procId 流程定义 ID
     * @return 角标；无记录返回 null
     */
    WorkflowBadge selectByProcId(String procId);

    /**
     * 按流程定义 ID 批量查询角标
     *
     * @param procIds 流程定义 ID 列表
     * @return 角标列表
     */
    List<WorkflowBadge> selectByProcIds(List<String> procIds);

    /**
     * 根据用户 ID 查询角标列表
     *
     * @param userId 用户 ID
     * @return 角标列表
     */
    List<WorkflowBadge> selectByUserId(Long userId);

    /**
     * 查询用户角标总数
     *
     * @param userId 用户 ID
     * @return 总角标数
     */
    Long selectTotalCountByUserId(Long userId);

    /**
     * 更新角标
     *
     * @return 受影响行数
     */
    int updateBadge(String procId, Long userId, Integer todoCount,
                    Integer doneCount, Integer ccCount, Integer totalCount);

    /**
     * 新增角标
     *
     * @param badge 角标领域模型
     * @return 受影响行数
     */
    int insert(WorkflowBadge badge);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按 procId 删除角标记录（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code workflowBadgeMapper.deleteByProcId} 直连。
     */
    int deleteByProcId(String procId);
}

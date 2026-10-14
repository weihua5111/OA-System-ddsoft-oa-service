package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.WorkflowStampUsage;

import java.util.List;

/**
 * 印章使用记录仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_stamp_usage 表的读写，应用层通过此接口记录/回查盖章轨迹，不直接依赖 Mapper/PO。
 * <p>
 * <b>为什么不并入 {@link WorkflowStampRepository}</b>：后者落 fe_workflow_stamp（印章主数据，
 * 用户维度），本端口落 fe_workflow_stamp_usage（盖章轨迹，流程实例维度），两张表语义与查询维度都不同，
 * 混在一个接口里会让调用方误以为同源（参照 ProcessDefinitionQueryRepository 的拆分先例）。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）完全由 infrastructure 侧 Mapper 决定，
 * 端口不再重复表达。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface WorkflowStampUsageRepository {

    /**
     * 按流程实例ID查询盖章记录（创建时间倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code WorkflowStampUsageMapper.selectByInstId} 自定义 SQL，
     * 过滤条件与排序逐字保留。
     *
     * @param instId 流程实例ID
     * @return 盖章记录列表；未命中返回空列表
     */
    List<WorkflowStampUsage> selectByInstId(String instId);

    /**
     * 按流程实例ID + 步骤ID查询盖章记录（创建时间倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code WorkflowStampUsageMapper.selectByInstIdAndStepId} 自定义 SQL，
     * 过滤条件与排序逐字保留。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 盖章记录列表；未命中返回空列表
     */
    List<WorkflowStampUsage> selectByInstIdAndStepId(String instId, String stepId);

    /**
     * 新增一条盖章记录。
     * <p>
     * 语义等价于 MyBatis-Plus BaseMapper.insert：id 为空时由 ASSIGN_ID 生成并回填，
     * 返回值携带回填后的主键，供调用方直接取用。
     *
     * @param usage 盖章记录领域模型
     * @return 保存后的盖章记录（含回填的主键 id）
     */
    WorkflowStampUsage insert(WorkflowStampUsage usage);

    /**
     * 按主键更新盖章记录（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 WorkflowStampService.deleteUsage 里"新建只带 id + delFlag 的对象再 updateById"的写法。
     *
     * @param usage 盖章记录领域模型（id 必须非空）
     * @return 受影响行数
     */
    int updateById(WorkflowStampUsage usage);
}

package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstRelatedData;

import java.util.List;

/**
 * 流程实例相关数据仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_inst_related_data 表的读写操作，应用层通过此接口访问相关数据，不直接依赖 Mapper/PO。
 * 与 {@code WorkflowRelatedDataRepository}（fe_workflow_related_data）是两张不同的表，端口分开，不可合并。
 *
 */
public interface InstRelatedDataRepository {

    /**
     * 保存一条相关数据
     * <p>
     * 语义等价于 Mapper 既有 {@code saveInstRelatedData}：主键 id 由调用方生成后写入。
     *
     * @param data 相关数据
     * @return 受影响行数
     */
    int save(InstRelatedData data);

    /**
     * 根据流程实例ID + 步骤ID查询相关数据列表（按 sort_no 升序）
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 相关数据列表，未命中时返回空列表
     */
    List<InstRelatedData> findByInstIdAndStepId(String instId, String stepId);

    /**
     * 根据主键查询单条相关数据
     *
     * @param id 主键
     * @return 相关数据，不存在时返回 null
     */
    InstRelatedData findById(String id);

    /**
     * 根据流程实例ID + 步骤ID删除相关数据
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 受影响行数
     */
    int deleteByInstIdAndStepId(String instId, String stepId);

    /**
     * 根据主键删除相关数据
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(String id);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除关联数据行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code InstRelatedDataMapper#deleteByInstId}
     * （真实表 fe_wf_inst_related_data），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}

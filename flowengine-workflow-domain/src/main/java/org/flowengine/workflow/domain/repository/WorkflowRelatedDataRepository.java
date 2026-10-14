package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.WorkflowRelatedData;

import java.util.List;

/**
 * 关联数据仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_related_data 表的读写操作，应用层通过此接口访问关联数据，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）完全由 infrastructure 侧 Mapper 决定，
 * 端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkflowRelatedDataRepository {

    /**
     * 根据流程实例ID查询关联数据列表（创建时间倒序）
     *
     * @param instId 流程实例ID
     * @return 关联数据列表，未命中时返回空列表
     */
    List<WorkflowRelatedData> findByInstId(String instId);

    /**
     * 根据流程实例ID + 步骤ID查询关联数据列表（创建时间倒序）
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 关联数据列表，未命中时返回空列表
     */
    List<WorkflowRelatedData> findByInstIdAndStepId(String instId, String stepId);

    /**
     * 根据流程实例ID + 数据类型查询关联数据列表（创建时间倒序）
     *
     * @param instId   流程实例ID
     * @param dataType 数据类型
     * @return 关联数据列表，未命中时返回空列表
     */
    List<WorkflowRelatedData> findByInstIdAndDataType(String instId, String dataType);

    /**
     * 根据主键查询单条关联数据
     *
     * @param id 主键
     * @return 关联数据，不存在时返回 null
     */
    WorkflowRelatedData findById(Long id);

    /**
     * 新增一条关联数据
     * <p>
     * 语义等价于 MyBatis-Plus BaseMapper.insert：id 为空时由 ASSIGN_ID 生成并回填。
     *
     * @param data 关联数据
     * @return 保存后的关联数据（含回填的主键 id）
     */
    WorkflowRelatedData insert(WorkflowRelatedData data);

    /**
     * 按主键整条更新关联数据
     *
     * @param data 关联数据（id 必填）
     * @return 受影响行数
     */
    int update(WorkflowRelatedData data);

    /**
     * 按主键删除关联数据
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);
}

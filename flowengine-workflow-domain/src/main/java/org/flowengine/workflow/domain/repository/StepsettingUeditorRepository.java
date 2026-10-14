package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.StepsettingUeditor;

/**
 * 编辑器组建设置仓储接口（domain 端口，对应 fe_wf_stepsetting_ueditor 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 InstinfoUeditorService 对 infrastructure
 * StepsettingUeditorMapper/StepsettingUeditorPO 的依赖收敛为领域语义，
 * 出参用领域模型 {@link StepsettingUeditor}。只放当前真正被调用的方法。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface StepsettingUeditorRepository {

    /**
     * 按流程ID + 步骤ID + 表单编辑器ID查询设置。
     * <p>等价转发 {@code StepsettingUeditorMapper.selectByProcIdAndStepId} 自定义 SQL。
     *
     * @param procId        流程ID
     * @param stepId        步骤ID
     * @param formEditorId  表单编辑器ID
     * @return 设置，不存在时返回 null
     */
    StepsettingUeditor findByProcIdAndStepId(String procId, String stepId, String formEditorId);

    /**
     * 新增一条设置。
     * <p>等价替换原 {@code StepsettingUeditorMapper.insert}：MyBatis-Plus BaseMapper 语义
     * 原样转发（id 由 ASSIGN_ID 生成、仅插入非 null 字段）。
     *
     * @param setting 待写入的设置（id 允许为 null）
     * @return 受影响行数
     */
    int insert(StepsettingUeditor setting);

    /**
     * 按主键更新设置。
     * <p>等价替换原 {@code StepsettingUeditorMapper.updateById}：MyBatis-Plus BaseMapper 语义
     * 原样转发（仅更新非 null 字段，WHERE id = 主键）。
     *
     * @param setting 待更新的设置（id 必须非空）
     * @return 受影响行数
     */
    int updateById(StepsettingUeditor setting);
}

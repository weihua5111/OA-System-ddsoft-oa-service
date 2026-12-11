package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.InstinfoUeditorStamp;

import java.util.List;

/**
 * 文档编辑器印章仓储接口（domain 端口，对应 fe_wf_instinfo_ueditor_stamp 表）。
 *
 * <p> 第 6 批新增：把 InstinfoUeditorService 对 infrastructure
 * InstinfoUeditorStampMapper/InstinfoUeditorStampPO 的依赖收敛为领域语义，
 * 出参用领域模型 {@link InstinfoUeditorStamp}。只放当前真正被调用的方法。
 *
 */
public interface InstinfoUeditorStampRepository {

    /**
     * 按实例ID查询印章列表。
     * <p>等价转发 {@code InstinfoUeditorStampMapper.selectByInstId} 自定义 SQL。
     *
     * @param instId 流程实例ID
     * @return 印章列表，未命中时返回空列表
     */
    List<InstinfoUeditorStamp> findByInstId(String instId);

    /**
     * 按实例ID + 步骤ID查询印章列表。
     * <p>等价转发 {@code InstinfoUeditorStampMapper.selectByInstIdAndStepId} 自定义 SQL。
     * 注意原调用点存在 {@code instId = null} 的传参（只按 stepId 查），端口不做前置拦截。
     *
     * @param instId 流程实例ID（可空）
     * @param stepId 步骤ID
     * @return 印章列表，未命中时返回空列表
     */
    List<InstinfoUeditorStamp> findByInstIdAndStepId(String instId, String stepId);

    /**
     * 新增一条印章记录。
     * <p>等价替换原 {@code InstinfoUeditorStampMapper.insert}：MyBatis-Plus BaseMapper 语义
     * 原样转发（id 由 ASSIGN_ID 生成、仅插入非 null 字段）。
     *
     * @param stamp 待写入的印章记录（id 允许为 null）
     * @return 受影响行数
     */
    int insert(InstinfoUeditorStamp stamp);

    /**
     * 按主键删除印章记录。
     * <p>等价转发 {@code InstinfoUeditorStampMapper.deleteById} 自定义 SQL，
     * 与 MyBatis-Plus {@code BaseMapper.deleteById} 同名但走本 Mapper 声明的方法。
     *
     * @param id 印章主键
     * @return 受影响行数
     */
    int deleteByStampId(Long id);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除印章位置行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code InstinfoUeditorStampMapper#deleteByInstId}
     * （真实表 fe_wf_instinfo_ueditor_stamp），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}

package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.InstinfoUeditorLog;

import java.util.List;

/**
 * 文档编辑器审阅记录仓储接口（domain 端口，对应 fe_wf_instinfo_ueditor_log 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 InstinfoUeditorService 对 infrastructure
 * InstinfoUeditorLogMapper/InstinfoUeditorLogPO 的依赖收敛为领域语义，
 * 出参用领域模型 {@link InstinfoUeditorLog}。只放当前真正被调用的方法。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface InstinfoUeditorLogRepository {

    /**
     * 按实例ID查询审阅记录。
     * <p>等价转发 {@code InstinfoUeditorLogMapper.selectByInstId} 自定义 SQL。
     *
     * @param instId 流程实例ID
     * @return 审阅记录列表，未命中时返回空列表
     */
    List<InstinfoUeditorLog> findByInstId(String instId);

    /**
     * 新增一条审阅记录。
     * <p>等价替换原 {@code InstinfoUeditorLogMapper.insert}：MyBatis-Plus BaseMapper 语义
     * 原样转发（id 由 ASSIGN_ID 生成、仅插入非 null 字段）。
     *
     * @param logEntry 待写入的审阅记录（id 允许为 null）
     * @return 受影响行数
     */
    int insert(InstinfoUeditorLog logEntry);
}

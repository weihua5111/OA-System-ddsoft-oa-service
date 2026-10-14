package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.InstinfoUeditor;

import java.util.List;

/**
 * 文档编辑器内容仓储接口（domain 端口，对应 fe_wf_instinfo_ueditor 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 InstinfoUeditorService 对 infrastructure
 * InstinfoUeditorMapper/InstinfoUeditorPO 的依赖收敛为领域语义，
 * 出参用领域模型 {@link InstinfoUeditor}。只放当前真正被调用的方法。
 *
 * <p>删除可见性（{@code del_flag}）、BaseMapper 的 id 生成语义全部由 infrastructure
 * 侧适配器决定，端口不再重复表达。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface InstinfoUeditorRepository {

    /**
     * 按实例ID + 对象ID 取最新版本。
     * <p>等价转发 {@code InstinfoUeditorMapper.selectLatestByInstId} 自定义 SQL。
     *
     * @param instId   流程实例ID
     * @param objectId 对象ID（可空）
     * @return 编辑器内容，不存在时返回 null
     */
    InstinfoUeditor findLatestByInstId(String instId, String objectId);

    /**
     * 按实例ID + 对象ID 查询编辑器内容列表。
     * <p>等价转发 {@code InstinfoUeditorMapper.selectByInstId} 自定义 SQL。
     *
     * @param instId   流程实例ID
     * @param objectId 对象ID（可空）
     * @return 编辑器内容列表，未命中时返回空列表
     */
    List<InstinfoUeditor> findByInstId(String instId, String objectId);

    /**
     * 新增一条编辑器内容。
     * <p>等价替换原 {@code InstinfoUeditorMapper.insert}：MyBatis-Plus BaseMapper 语义
     * 原样转发（id 由 ASSIGN_ID 生成、仅插入非 null 字段）。
     *
     * @param editor 待写入的编辑器内容（id 允许为 null）
     * @return 受影响行数
     */
    int insert(InstinfoUeditor editor);
}

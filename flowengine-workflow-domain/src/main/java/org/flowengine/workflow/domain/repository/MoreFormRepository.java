package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.form.MoreForm;

import java.util.List;

/**
 * 关联表单（MoreForm）仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_more_form 表的读写操作，应用层通过此接口访问关联表单数据，不直接依赖 Mapper/PO。
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）与 limit 上限均由 infrastructure 侧决定。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface MoreFormRepository {

    /**
     * 统计指定流程实例 + 表单ID + 版本号的关联记录数
     *
     * @param instId      流程实例ID
     * @param formId      业务表单ID
     * @param formVersion 业务表单版本
     * @return 记录数量
     */
    int countByInstIdAndFormId(String instId, Long formId, Integer formVersion);

    /**
     * 新增一条关联表单记录
     * <p>
     * 语义等价于 MyBatis-Plus BaseMapper.insert：id 为空时由 ASSIGN_ID 生成并回填。
     *
     * @param form 关联表单记录
     * @return 保存后的关联表单记录（含回填的主键 id）
     */
    MoreForm insert(MoreForm form);

    /**
     * 按流程实例ID查询关联表单列表（创建时间倒序，最多 limit 条）
     *
     * @param instId 流程实例ID
     * @param limit  返回条数上限
     * @return 关联表单列表，未命中时返回空列表
     */
    List<MoreForm> findByInstId(String instId, int limit);

    /**
     * 按流程定义ID + 步骤ID查询关联表单列表（创建时间倒序，最多 limit 条）
     *
     * @param procId 流程定义ID
     * @param stepId 步骤定义Key
     * @param limit  返回条数上限
     * @return 关联表单列表，未命中时返回空列表
     */
    List<MoreForm> findByProcIdAndStepId(String procId, String stepId, int limit);
}

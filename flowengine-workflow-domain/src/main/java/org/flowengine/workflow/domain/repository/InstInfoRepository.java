package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstInfo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 流程实例信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_inst_info 表的查询操作，
 * 应用层通过此接口访问实例数据，不直接依赖 Mapper/PO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 2026-09-05 扩展业务字段查询方法
 */
public interface InstInfoRepository {

    /**
     * 按 instId 查询单条实例（含快照字段）
     *
     * @param instId 实例 ID
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByInstId(String instId);

    /**
     * 按 taskid 查询流程实例
     *
     * @param taskid 任务 ID
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByTaskid(String taskid);

    /**
     * 按 procKey 查询流程实例列表
     *
     * @param procKey 流程键
     * @return 实例列表
     */
    List<InstInfo> findByProcKey(String procKey);

    /**
     * 按 businessKey 查询流程实例
     *
     * @param businessKey 业务键
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByBusinessKey(String businessKey);

    /**
     * 按 formId 查询流程实例列表
     *
     * @param formId 表单 ID
     * @return 实例列表
     */
    List<InstInfo> findByFormId(String formId);

    /**
     * 统计未删除的流程实例总数
     *
     * @return 实例数量
     */
    long countNotDeleted();

    /**
     * 按发起人分组统计"我的申请"分类角标数量
     * <p>
     * 关联 fe_wf_process_definition 按 category_id 聚合，
     * 只统计运行中（status NOT IN (3,9,99)）且未删除的实例。
     *
     * @param userId 当前用户 ID
     * @return 每行 {categoryId: String, cnt: Long}
     */
    List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId);
}

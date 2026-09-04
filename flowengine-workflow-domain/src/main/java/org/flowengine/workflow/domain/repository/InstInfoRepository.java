package org.flowengine.workflow.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * 流程实例信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_inst_info 表的统计查询操作，
 * 应用层通过此接口完成分类角标和监控数据统计，不直接依赖 Mapper/PO。
 *
 * @author Devin
 * @date 2026-09-04
 */
public interface InstInfoRepository {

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

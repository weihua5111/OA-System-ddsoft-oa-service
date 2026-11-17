package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.domain.query.FePartnerApprovalTaskQuery;

import java.util.List;

/**
 * 统一审批待办仓储端口（契约 05 卷 §5.9 专项族 workflow）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * SLA 排序为跨 source 派生计算（零裸 SQL）⇒ selectList 无分页（过滤 source/status/keyword，order id asc），
 * 由应用层内存 SLA 排序+分页。仅 task/list + handle 端点 ⇒ 无 insert/delete；handle 经 update（无乐观锁）。
 */
public interface FePartnerApprovalTaskRepository {

    /** 条件过滤全量列表（无分页，order id asc），供应用层内存 SLA 排序+分页 */
    List<FePartnerApprovalTask> selectList(FePartnerApprovalTaskQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerApprovalTask selectById(Long id);

    /** 整行更新（updateById，无乐观锁），返回影响行数 */
    int update(FePartnerApprovalTask entity);
}
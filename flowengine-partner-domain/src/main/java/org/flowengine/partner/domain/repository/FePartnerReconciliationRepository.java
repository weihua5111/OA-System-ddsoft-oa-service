package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;

import java.util.Collection;

/**
 * 对账单仓储端口（契约 02 §2.1 通用资源 reconciliation，独立 owner 档）。
 */
public interface FePartnerReconciliationRepository {

    PageResult<FePartnerReconciliation> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                             String recNo, String supplier, String period, String status,
                                             String sort, String orderDirection);

    FePartnerReconciliation selectById(Long id);

    /** recNo 为 null 时统计全部有效行（系统编号 REC2026+序号 用） */
    int countByRecNo(String recNo);

    Long insert(FePartnerReconciliation entity);

    int update(FePartnerReconciliation entity);

    int deleteByIds(Collection<Long> ids);
}
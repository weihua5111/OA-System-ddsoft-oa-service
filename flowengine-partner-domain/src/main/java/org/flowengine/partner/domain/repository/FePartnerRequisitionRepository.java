package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRequisition;

import java.util.Collection;

/**
 * 请购单仓储端口（契约 02 §2.1 通用资源 requisition，独立 owner 档）。
 */
public interface FePartnerRequisitionRepository {

    PageResult<FePartnerRequisition> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          String reqNo, String dept, String material, String status,
                                          String sort, String orderDirection);

    FePartnerRequisition selectById(Long id);

    /** reqNo 为 null 时统计全部有效行（系统编号 REQ2026+序号 用） */
    int countByReqNo(String reqNo);

    Long insert(FePartnerRequisition entity);

    int update(FePartnerRequisition entity);

    int deleteByIds(Collection<Long> ids);
}
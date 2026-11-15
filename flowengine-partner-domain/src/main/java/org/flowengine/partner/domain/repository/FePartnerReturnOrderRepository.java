package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReturnOrder;

import java.util.Collection;

/**
 * 采购退货单仓储端口（契约 02 §2.1 通用资源 returnOrder，独立 owner 档）。
 */
public interface FePartnerReturnOrderRepository {

    PageResult<FePartnerReturnOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          String retNo, String poNo, String supplier, String status,
                                          String sort, String orderDirection);

    FePartnerReturnOrder selectById(Long id);

    /** retNo 为 null 时统计全部有效行（系统编号 RET2026+序号 用） */
    int countByRetNo(String retNo);

    Long insert(FePartnerReturnOrder entity);

    int update(FePartnerReturnOrder entity);

    int deleteByIds(Collection<Long> ids);
}
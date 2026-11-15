package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;

import java.util.Collection;

/**
 * 采购订单仓储端口（契约 02 §2.3，独立 owner 档）。
 */
public interface FePartnerPurchaseOrderRepository {

    /** 分页（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerPurchaseOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                            String poNo, Long partnerId, String status, String buyer,
                                            String sort, String orderDirection);

    FePartnerPurchaseOrder selectById(Long id);

    /** 未删除记录中订单号计数（唯一性校验） */
    int countByPoNo(String poNo);

    Long insert(FePartnerPurchaseOrder order);

    /** 乐观锁更新，返回受影响行数（0=版本冲突） */
    int update(FePartnerPurchaseOrder order);

    int deleteByIds(Collection<Long> ids);
}

package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;

import java.util.Collection;
import java.util.List;

/**
 * 交付里程碑仓储端口（契约 02 §2.3，owner/dept 随订单继承）。
 */
public interface FePartnerDeliveryMilestoneRepository {

    PageResult<FePartnerDeliveryMilestone> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                Long poId, String status, String name,
                                                String sort, String orderDirection);

    /** 某订单的全部有效里程碑（详情时间线用） */
    List<FePartnerDeliveryMilestone> selectByPoId(Long poId);

    FePartnerDeliveryMilestone selectById(Long id);

    Long insert(FePartnerDeliveryMilestone milestone);

    int update(FePartnerDeliveryMilestone milestone);

    int deleteByIds(Collection<Long> ids);

    /** 逻辑删除某订单的全部里程碑（删除订单时级联） */
    int deleteByPoId(Long poId);
}

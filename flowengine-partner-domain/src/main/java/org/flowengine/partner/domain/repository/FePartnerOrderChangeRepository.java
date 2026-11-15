package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;

import java.util.Collection;
import java.util.List;

/**
 * 订单变更申请仓储端口（契约 02 §2.3，owner/dept 随订单继承）。
 */
public interface FePartnerOrderChangeRepository {

    PageResult<FePartnerOrderChange> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          Long poId, String type, String status,
                                          String sort, String orderDirection);

    /** 某订单的全部有效变更申请（详情用） */
    List<FePartnerOrderChange> selectByPoId(Long poId);

    FePartnerOrderChange selectById(Long id);

    Long insert(FePartnerOrderChange change);

    int update(FePartnerOrderChange change);

    int deleteByIds(Collection<Long> ids);

    /** 逻辑删除某订单的全部变更申请（删除订单时级联） */
    int deleteByPoId(Long poId);
}

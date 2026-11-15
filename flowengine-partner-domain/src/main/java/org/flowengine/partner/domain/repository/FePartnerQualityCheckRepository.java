package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;

import java.util.Collection;
import java.util.List;

/**
 * 质检记录仓储端口（契约 02 §2.3，owner/dept 随订单继承）。
 */
public interface FePartnerQualityCheckRepository {

    PageResult<FePartnerQualityCheck> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                           Long poId, Long asnId, Long partnerId, String result,
                                           String sort, String orderDirection);

    /** 某订单的全部有效质检记录（一次合格率用） */
    List<FePartnerQualityCheck> selectByPoId(Long poId);

    /** 某 ASN 的全部有效质检记录 */
    List<FePartnerQualityCheck> selectByAsnId(Long asnId);

    FePartnerQualityCheck selectById(Long id);

    Long insert(FePartnerQualityCheck check);

    int update(FePartnerQualityCheck check);

    int deleteByIds(Collection<Long> ids);

    /** 逻辑删除某订单的全部质检记录（删除订单时级联） */
    int deleteByPoId(Long poId);

    int deleteByAsnId(Long asnId);
}

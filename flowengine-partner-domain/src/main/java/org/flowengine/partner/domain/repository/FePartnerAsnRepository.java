package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAsn;

import java.util.Collection;
import java.util.List;

/**
 * 到货通知单 ASN 仓储端口（契约 02 §2.3，owner/dept 随订单继承）。
 */
public interface FePartnerAsnRepository {

    PageResult<FePartnerAsn> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                  String asnNo, Long poId, Long partnerId, String status,
                                  String sort, String orderDirection);

    /** 某订单的全部有效 ASN（累计收货量 / 详情用） */
    List<FePartnerAsn> selectByPoId(Long poId);

    FePartnerAsn selectById(Long id);

    int countByAsnNo(String asnNo);

    Long insert(FePartnerAsn asn);

    int update(FePartnerAsn asn);

    int deleteByIds(Collection<Long> ids);

    /** 逻辑删除某订单的全部 ASN（删除订单时级联） */
    int deleteByPoId(Long poId);
}

package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;

import java.util.Collection;
import java.util.List;

/**
 * 询价报价仓储端口（契约 02 §2.3）。
 */
public interface FePartnerRfqQuoteRepository {

    PageResult<FePartnerRfqQuote> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                       Long rfqId, Long partnerId, String status,
                                       String sort, String orderDirection);

    /** 某询价单的全部有效报价（评分重算 / 定标用） */
    List<FePartnerRfqQuote> selectByRfqId(Long rfqId);

    FePartnerRfqQuote selectById(Long id);

    /** 同 RFQ 同伙伴的非 rejected 报价（提交去重覆盖用），无则 null */
    FePartnerRfqQuote selectActiveByRfqAndPartner(Long rfqId, Long partnerId);

    Long insert(FePartnerRfqQuote quote);

    int update(FePartnerRfqQuote quote);

    int deleteByIds(Collection<Long> ids);

    /** 逻辑删除某询价单的全部报价（删除询价单时级联） */
    int deleteByRfqId(Long rfqId);
}
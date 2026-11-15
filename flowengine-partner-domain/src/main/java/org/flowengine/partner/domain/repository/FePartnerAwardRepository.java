package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAward;

import java.util.List;

/**
 * 授标份额仓储端口（契约 02 §2.4）。
 */
public interface FePartnerAwardRepository {

    PageResult<FePartnerAward> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                    Long rfqId, Long partnerId, String sort, String orderDirection);

    /** 某询价单的全部有效授标（份额合计校验 / 撤标用） */
    List<FePartnerAward> selectByRfqId(Long rfqId);

    Long insert(FePartnerAward award);

    /** 逻辑删除某询价单的全部授标（重新定标前整体替换） */
    int deleteByRfqId(Long rfqId);
}
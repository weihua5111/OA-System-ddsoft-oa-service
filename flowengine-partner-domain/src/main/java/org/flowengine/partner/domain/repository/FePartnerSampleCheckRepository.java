package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;

import java.util.Collection;
import java.util.List;

/**
 * 样品验证仓储端口（契约 02 §2.5，独立 owner 档）。
 */
public interface FePartnerSampleCheckRepository {

    PageResult<FePartnerSampleCheck> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          String sampleNo, Long partnerId, String category, String status,
                                          String keyword, String sort, String orderDirection);

    FePartnerSampleCheck selectById(Long id);

    /** sampleNo 为 null 时统计全部有效行（系统编号 SP-2026-序号 用） */
    int countBySampleNo(String sampleNo);

    /** 范围收敛后的全量行（指标卡/伙伴统计/合格率面板用，不分页） */
    List<FePartnerSampleCheck> selectByScope(Long ownerId, Long deptId);

    Long insert(FePartnerSampleCheck entity);

    int update(FePartnerSampleCheck entity);

    int deleteByIds(Collection<Long> ids);
}
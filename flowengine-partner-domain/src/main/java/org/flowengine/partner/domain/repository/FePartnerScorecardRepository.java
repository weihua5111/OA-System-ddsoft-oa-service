package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerScorecard;

import java.util.Collection;

/**
 * 绩效记分卡仓储端口（契约 05 卷 §5.3 专项族 performance）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 契约 list 无筛选参数，selectPage 不带 query；无归属列，不做 owner 收敛。
 */
public interface FePartnerScorecardRepository {

    PageResult<FePartnerScorecard> selectPage(int pageNum, int pageSize);

    FePartnerScorecard selectById(Long id);

    Long insert(FePartnerScorecard entity);

    int update(FePartnerScorecard entity);

    int deleteByIds(Collection<Long> ids);
}

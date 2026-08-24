package org.flowengine.market.application.ranking.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.application.common.vo.BookRankingVO;
import org.flowengine.market.application.common.vo.ContributorVO;
import org.flowengine.market.application.ranking.service.MarketRankingService;
import org.flowengine.market.infrastructure.mapper.MarketContributorMapper;
import org.flowengine.market.infrastructure.persistence.MarketContributorPO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 排行榜服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class MarketRankingServiceImpl implements MarketRankingService {

    private final MarketContributorMapper contributorMapper;

    @Override
    public List<BookRankingVO> getBookRanking(String type, int limit) {
        log.info("获取书籍排行榜, type={}, limit={}", type, limit);
        return new ArrayList<>();
    }

    @Override
    public List<ContributorVO> getContributorRanking(String type, int limit) {
        log.info("获取贡献者排行榜, type={}, limit={}", type, limit);
        List<MarketContributorPO> contributors;
        if (type != null && !type.isBlank()) {
            contributors = contributorMapper.selectByModule(type);
        } else {
            contributors = contributorMapper.selectList(null);
        }
        List<ContributorVO> ranking = contributors.stream()
                .limit(limit)
                .map(this::convertToVO)
                .collect(Collectors.toList());

        return IntStream.range(0, ranking.size())
                .mapToObj(i -> {
                    ContributorVO vo = ranking.get(i);
                    vo.setRank(i + 1);
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private ContributorVO convertToVO(MarketContributorPO contributor) {
        ContributorVO vo = new ContributorVO();
        vo.setUserId(contributor.getUserId());
        vo.setUserName(contributor.getUserName());
        vo.setAvatar(contributor.getAvatar());
        vo.setContributionValue(contributor.getTotalEdit() != null ? contributor.getTotalEdit().longValue() : 0L);
        vo.setWorkCount(contributor.getWikiCount() != null ? contributor.getWikiCount() : 0);
        return vo;
    }
}

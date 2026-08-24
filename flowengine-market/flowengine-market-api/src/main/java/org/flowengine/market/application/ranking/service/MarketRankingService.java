package org.flowengine.market.application.ranking.service;

import org.flowengine.market.application.common.vo.BookRankingVO;
import org.flowengine.market.application.common.vo.ContributorVO;

import java.util.List;

/**
 * 排行榜服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MarketRankingService {

    /**
     * 获取书籍排行榜
     *
     * @param type 类型
     * @param limit 数量
     * @return 书籍排行榜
     */
    List<BookRankingVO> getBookRanking(String type, int limit);

    /**
     * 获取贡献者排行榜
     *
     * @param type 类型
     * @param limit 数量
     * @return 贡献者排行榜
     */
    List<ContributorVO> getContributorRanking(String type, int limit);
}

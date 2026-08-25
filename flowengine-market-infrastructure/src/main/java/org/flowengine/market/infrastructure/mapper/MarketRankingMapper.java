package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.market.infrastructure.persistence.MarketBookPO;
import org.flowengine.market.infrastructure.persistence.MarketContributorPO;
import org.flowengine.market.infrastructure.persistence.MarketRankingPO;

import java.util.List;

/**
 * 排行榜信息Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketRankingMapper extends BaseMapper<MarketRankingPO> {

    /**
     * 查询图书排行：SELECT * FROM market_book ORDER BY read_count DESC LIMIT #{limit}
     *
     * @param limit 限制数量
     * @return 图书排行列表
     */
    @Select("SELECT b.* FROM market_book b ORDER BY b.read_count DESC LIMIT #{limit}")
    List<MarketBookPO> selectBookRanking(@Param("limit") int limit);

    /**
     * 查询用户贡献排行
     *
     * @param module 模块标识
     * @param limit  限制数量
     * @return 贡献者排行列表
     */
    List<MarketContributorPO> selectContributorRanking(@Param("module") String module, @Param("limit") int limit);
}

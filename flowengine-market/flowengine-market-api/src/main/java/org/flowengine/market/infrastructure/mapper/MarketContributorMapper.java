package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.market.infrastructure.persistence.MarketContributorPO;

import java.util.List;

/**
 * 贡献者信息Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketContributorMapper extends BaseMapper<MarketContributorPO> {

    /**
     * 按模块查询贡献者列表
     *
     * @param module 模块标识
     * @return 贡献者列表
     */
    @Select("SELECT id, user_id, user_name, avatar, module, wiki_count, answer_count, total_edit, create_time, update_time, del_flag FROM market_contributor WHERE module = #{module} ORDER BY total_edit DESC")
    List<MarketContributorPO> selectByModule(@Param("module") String module);

    /**
     * 查询用户贡献者信息
     *
     * @param userId 用户ID
     * @param module 模块标识
     * @return 贡献者信息
     */
    @Select("SELECT id, user_id, user_name, avatar, module, wiki_count, answer_count, total_edit, create_time, update_time, del_flag FROM market_contributor WHERE user_id = #{userId} AND module = #{module}")
    MarketContributorPO selectByUserIdAndModule(@Param("userId") String userId, @Param("module") String module);
}

package org.flowengine.search.infrastructure.search.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.search.infrastructure.search.persistence.FeSearchTrendingPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 热门搜索Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeSearchTrendingMapper extends BaseMapper<FeSearchTrendingPO> {

    /**
     * 获取热门关键词TOP N
     */
    List<FeSearchTrendingPO> selectTopKeywords(@Param("limit") int limit);

    /**
     * 根据关键词查找
     */
    FeSearchTrendingPO selectByKeyword(@Param("keyword") String keyword);

    /**
     * 原子递增搜索次数
     */
    @Update("UPDATE fe_search_trending SET search_count = search_count + 1, " +
            "last_search_time = CURRENT_TIMESTAMP WHERE keyword = #{keyword} AND del_flag = '0'")
    int incrementSearchCount(@Param("keyword") String keyword);
}

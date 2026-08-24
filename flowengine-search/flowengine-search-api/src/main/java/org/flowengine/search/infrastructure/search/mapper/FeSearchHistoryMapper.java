package org.flowengine.search.infrastructure.search.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.search.infrastructure.search.persistence.FeSearchHistoryPO;

import java.util.List;

/**
 * 搜索历史Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeSearchHistoryMapper extends BaseMapper<FeSearchHistoryPO> {

    /**
     * 查询用户搜索历史
     */
    List<FeSearchHistoryPO> selectByUserId(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 查询关键词建议
     */
    List<String> selectKeywordSuggestions(@Param("keyword") String keyword, @Param("limit") int limit);

    /**
     * 统计用户搜索历史数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 删除用户最早的搜索历史
     */
    int deleteOldestByUserId(@Param("userId") String userId, @Param("keepCount") int keepCount);
}

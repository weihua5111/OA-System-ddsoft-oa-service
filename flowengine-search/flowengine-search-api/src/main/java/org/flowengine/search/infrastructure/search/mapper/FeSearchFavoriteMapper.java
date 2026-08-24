package org.flowengine.search.infrastructure.search.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.search.infrastructure.search.persistence.FeSearchFavoritePO;

import java.util.List;

/**
 * 搜索收藏Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeSearchFavoriteMapper extends BaseMapper<FeSearchFavoritePO> {

    /**
     * 查询用户收藏列表
     */
    List<FeSearchFavoritePO> selectByUserId(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 查询用户收藏数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 检查是否已收藏
     */
    FeSearchFavoritePO selectBySourceId(@Param("userId") String userId, @Param("sourceId") String sourceId);
}

package org.flowengine.home.domain.model.home.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserFavoritePO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-用户收藏 Mapper接口
 */
@Mapper
public interface FeUserFavoriteMapper extends BaseMapper<FeUserFavoritePO> {

    /**
     * 20260328-陈伟华-分页查询收藏用户
     */
    List<Map<String, Object>> selectFavoritesByUserId(@Param("userId") String userId,
                                                       @Param("keyword") String keyword,
                                                       @Param("offset") int offset,
                                                       @Param("limit") int limit);

    /**
     * 20260328-陈伟华-统计收藏数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-检查是否已收藏
     */
    int checkFavoriteExists(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);

    /**
     * 20260328-陈伟华-添加收藏
     */
    int insertFavorite(@Param("userId") String userId,
                       @Param("favoriteUserId") String favoriteUserId,
                       @Param("favoriteUserName") String favoriteUserName,
                       @Param("createBy") String createBy);

    /**
     * 20260328-陈伟华-移除收藏
     */
    int deleteFavorite(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);

    /**
     * 20260328-陈伟华-获取收藏用户详情
     */
    Map<String, Object> selectFavoriteDetail(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);
}

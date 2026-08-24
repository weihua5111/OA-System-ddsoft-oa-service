package org.flowengine.home.domain.model.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserFavoritePO;

import java.util.List;
import java.util.Map;

/**
 * 用户收藏 Mapper
 */
@Mapper
public interface FeUserFavoriteMapper {

    List<Map<String, Object>> selectFavoritesByUserId(@Param("userId") String userId, @Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    int countByUserId(@Param("userId") String userId);

    int checkFavoriteExists(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);

    int insertFavorite(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId, @Param("favoriteUserName") String favoriteUserName, @Param("createBy") String createBy);

    int deleteFavorite(@Param("userId") String userId, @Param("favoriteUserId") String favoriteUserId);
}

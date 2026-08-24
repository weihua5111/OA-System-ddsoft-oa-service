package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.workflow.infrastructure.portal.persistence.SearchFavoritePO;

import java.util.List;

/**
 * 搜索收藏Mapper接口
 */
@Mapper
public interface SearchFavoriteMapper extends BaseMapper<SearchFavoritePO> {

    /**
     * 查询用户所有收藏（按排序值升序）
     */
    @Select("SELECT * FROM fe_search_favorite WHERE user_id = #{userId} ORDER BY sort_order ASC")
    List<SearchFavoritePO> selectByUserId(@Param("userId") String userId);

    /**
     * 根据ID和用户ID查询收藏
     */
    @Select("SELECT * FROM fe_search_favorite WHERE id = #{id} AND user_id = #{userId}")
    SearchFavoritePO selectByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 检查关键词是否已收藏
     */
    @Select("SELECT COUNT(*) FROM fe_search_favorite WHERE user_id = #{userId} AND keyword = #{keyword}")
    int countByUserIdAndKeyword(@Param("userId") String userId, @Param("keyword") String keyword);

    /**
     * 删除用户指定ID的收藏
     */
    @Delete("DELETE FROM fe_search_favorite WHERE id = #{id} AND user_id = #{userId}")
    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 清空用户所有收藏
     */
    @Delete("DELETE FROM fe_search_favorite WHERE user_id = #{userId}")
    int deleteAllByUserId(@Param("userId") String userId);
}

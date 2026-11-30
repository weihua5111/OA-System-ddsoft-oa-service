package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserBrowsePO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Mapper
 */
@Mapper
public interface FeUserBrowseMapper {

    /**
     */
    int insert(FeUserBrowsePO po);

    /**
     */
    int updateById(FeUserBrowsePO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    @Select("SELECT * FROM fe_user_browse WHERE id = #{id} AND del_flag = '0'")
    FeUserBrowsePO selectById(@Param("id") Long id);

    /**
     */
    List<Map<String, Object>> selectBrowseHistory(@Param("userId") String userId,
                                                   @Param("browseType") String browseType,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_user_browse WHERE user_id = #{userId} AND del_flag = '0'")
    int countBrowseHistory(@Param("userId") String userId);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_user_browse WHERE user_id = #{userId} AND browse_type = #{browseType} AND del_flag = '0'")
    int countBrowseHistoryByType(@Param("userId") String userId, @Param("browseType") String browseType);

    /**
     */
    int deleteByUserId(@Param("userId") String userId);

    /**
     */
    int deleteByUserIdAndType(@Param("userId") String userId, @Param("browseType") String browseType);

    /**
     */
    int deleteByUserIdAndBeforeTime(@Param("userId") String userId, @Param("beforeTime") LocalDateTime beforeTime);

    /**
     */
    List<Map<String, Object>> selectRecentBrowseDistinct(@Param("userId") String userId,
                                                         @Param("limit") int limit);

    /**
     */
    @Select("SELECT COUNT(*) FROM fe_user_browse WHERE user_id = #{userId} AND browse_id = #{browseId} AND del_flag = '0'")
    int countByBrowseId(@Param("userId") String userId, @Param("browseId") Long browseId);

    /**
     */
    List<Map<String, Object>> selectBrowseStatsByType(@Param("userId") String userId);

    /**
     */
    int insertBatch(@Param("list") List<FeUserBrowsePO> list);
}

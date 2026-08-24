package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserBrowsePO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 20260603-用户浏览足迹 Mapper
 */
@Mapper
public interface FeUserBrowseMapper {

    /**
     * 20260603-插入浏览记录
     */
    int insert(FeUserBrowsePO po);

    /**
     * 20260603-更新浏览记录
     */
    int updateById(FeUserBrowsePO po);

    /**
     * 20260603-删除浏览记录
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-根据ID查询
     */
    @Select("SELECT * FROM fe_user_browse WHERE id = #{id} AND del_flag = '0'")
    FeUserBrowsePO selectById(@Param("id") Long id);

    /**
     * 20260603-查询用户的浏览历史（分页）
     */
    List<Map<String, Object>> selectBrowseHistory(@Param("userId") String userId,
                                                   @Param("browseType") String browseType,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /**
     * 20260603-统计用户的浏览历史数量
     */
    @Select("SELECT COUNT(*) FROM fe_user_browse WHERE user_id = #{userId} AND del_flag = '0'")
    int countBrowseHistory(@Param("userId") String userId);

    /**
     * 20260603-按类型统计用户的浏览历史数量
     */
    @Select("SELECT COUNT(*) FROM fe_user_browse WHERE user_id = #{userId} AND browse_type = #{browseType} AND del_flag = '0'")
    int countBrowseHistoryByType(@Param("userId") String userId, @Param("browseType") String browseType);

    /**
     * 20260603-清除用户的浏览历史
     */
    int deleteByUserId(@Param("userId") String userId);

    /**
     * 20260603-清除用户指定类型的浏览历史
     */
    int deleteByUserIdAndType(@Param("userId") String userId, @Param("browseType") String browseType);

    /**
     * 20260603-清除用户指定时间之前的浏览历史
     */
    int deleteByUserIdAndBeforeTime(@Param("userId") String userId, @Param("beforeTime") LocalDateTime beforeTime);

    /**
     * 20260603-查询用户最近浏览记录（去重，按browse_id分组取最新）
     */
    List<Map<String, Object>> selectRecentBrowseDistinct(@Param("userId") String userId,
                                                         @Param("limit") int limit);

    /**
     * 20260603-统计浏览次数（按浏览对象）
     */
    @Select("SELECT COUNT(*) FROM fe_user_browse WHERE user_id = #{userId} AND browse_id = #{browseId} AND del_flag = '0'")
    int countByBrowseId(@Param("userId") String userId, @Param("browseId") Long browseId);

    /**
     * 20260603-查询用户浏览统计（按类型分组）
     */
    List<Map<String, Object>> selectBrowseStatsByType(@Param("userId") String userId);

    /**
     * 20260603-批量插入浏览记录
     */
    int insertBatch(@Param("list") List<FeUserBrowsePO> list);
}

package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.infrastructure.im.po.ImCustomListUserPO;

/**
 * ImCustomListUser Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface ImCustomListUserMapper extends BaseMapper<ImCustomListUserPO> {

    /**
     * Find members by custom list ID
     */
    @Select("SELECT * FROM im_custom_list_user WHERE custom_list_id = #{customListId} AND del_flag = '0' ORDER BY member_order ASC, add_time DESC")
    IPage<ImCustomListUserPO> selectMembersByListId(Page<ImCustomListUserPO> page, @Param("customListId") String customListId);

    /**
     * Check if user exists in custom list
     */
    @Select("SELECT COUNT(1) FROM im_custom_list_user WHERE custom_list_id = #{customListId} AND user_id = #{userId} AND del_flag = '0'")
    int countByCustomListIdAndUserId(@Param("customListId") String customListId, @Param("userId") Long userId);

    /**
     * Soft-delete member by custom list ID and user ID
     */
    @Update("UPDATE im_custom_list_user SET del_flag = '1' WHERE custom_list_id = #{customListId} AND user_id = #{userId}")
    int deleteByCustomListIdAndUserId(@Param("customListId") String customListId, @Param("userId") Long userId);

    /**
     * Count members by custom list ID
     */
    @Select("SELECT COUNT(1) FROM im_custom_list_user WHERE custom_list_id = #{customListId} AND del_flag = '0'")
    int countByCustomListId(@Param("customListId") String customListId);
}

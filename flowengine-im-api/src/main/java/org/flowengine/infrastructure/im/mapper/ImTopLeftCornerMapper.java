package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.infrastructure.im.po.ImTopLeftCornerPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ImTopLeftCorner Mapper
 * <p>
 * MyBatis-Plus BaseMapper with custom queries for corner UI customization
 *
 * @author 陈伟华
 */
@Mapper
public interface ImTopLeftCornerMapper extends BaseMapper<ImTopLeftCornerPO> {

    /**
     * Query active corners by user ID
     */
    @Select("SELECT * FROM im_top_left_corner " +
            "WHERE user_id = #{userId} " +
            "AND is_enabled = true " +
            "AND (start_time IS NULL OR start_time <= #{now}) " +
            "AND (end_time IS NULL OR end_time >= #{now}) " +
            "ORDER BY corner_order ASC, id ASC")
    List<ImTopLeftCornerPO> selectActiveByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    /**
     * Query corners by user ID with pagination
     */
    @Select("SELECT * FROM im_top_left_corner " +
            "WHERE user_id = #{userId} " +
            "ORDER BY corner_order ASC, id ASC")
    IPage<ImTopLeftCornerPO> selectByUserIdPage(
            Page<ImTopLeftCornerPO> page,
            @Param("userId") Long userId
    );

    /**
     * Increment click count atomically
     */
    @Update("UPDATE im_top_left_corner " +
            "SET click_count = click_count + 1, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id}")
    int incrementClickCount(@Param("id") Long id);

    /**
     * Increment show count atomically
     */
    @Update("UPDATE im_top_left_corner " +
            "SET show_count = show_count + 1, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id}")
    int incrementShowCount(@Param("id") Long id);
}

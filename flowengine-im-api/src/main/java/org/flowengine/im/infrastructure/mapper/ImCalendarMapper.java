package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.domain.model.entity.ImCalendar;

import java.util.List;

/**
 * IM 日历 Mapper（对齐 im_calendar 实表）
 */
@Mapper
public interface ImCalendarMapper extends BaseMapper<ImCalendar> {

    @Select("""
            SELECT id, title, start_time, end_time, all_day, color, user_id, user_name, dept_id, dept_name,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_calendar
            WHERE id = #{id} AND del_flag = '0'
            """)
    ImCalendar selectCalendarById(@Param("id") Long id);

    @Select("""
            SELECT id, title, start_time, end_time, all_day, color, user_id, user_name, dept_id, dept_name,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_calendar
            WHERE user_id = #{userId} AND del_flag = '0'
            ORDER BY start_time ASC
            """)
    List<ImCalendar> selectByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT id, title, start_time, end_time, all_day, color, user_id, user_name, dept_id, dept_name,
                   create_by, create_time, update_by, update_time,
                   CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END AS del_flag,
                   remark
            FROM im_calendar
            WHERE del_flag = '0'
            ORDER BY start_time ASC
            """)
    List<ImCalendar> selectAllActive();

    @Insert("""
            INSERT INTO im_calendar (title, start_time, end_time, all_day, color, user_id, user_name,
                                     dept_id, dept_name, status, del_flag, create_by, create_time, update_by, update_time, remark)
            VALUES (#{title}, #{startTime}, #{endTime}, COALESCE(#{allDay}, '0'), #{color}, #{userId}, #{userName},
                    #{deptId}, #{deptName}, '0', '0', #{createBy}, COALESCE(#{createTime}, NOW()),
                    #{updateBy}, COALESCE(#{updateTime}, NOW()), #{remark})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCalendar(ImCalendar calendar);

    @Update("""
            UPDATE im_calendar SET title = #{title}, start_time = #{startTime}, end_time = #{endTime},
                   all_day = #{allDay}, color = #{color}, user_name = #{userName},
                   dept_id = #{deptId}, dept_name = #{deptName},
                   update_by = #{updateBy}, update_time = NOW(), remark = #{remark}
            WHERE id = #{id} AND del_flag = '0'
            """)
    int updateCalendar(ImCalendar calendar);

    @Update("UPDATE im_calendar SET start_time = #{startTime}, end_time = #{endTime}, update_time = NOW() WHERE id = #{id} AND del_flag = '0'")
    int updateTimeRange(@Param("id") Long id, @Param("startTime") String startTime, @Param("endTime") String endTime);

    @Update("UPDATE im_calendar SET del_flag = '1', update_time = NOW() WHERE id = #{id}")
    int softDeleteById(@Param("id") Long id);
}

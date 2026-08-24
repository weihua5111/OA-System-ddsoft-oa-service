package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysUserJob;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户工作经历Mapper接口
 */
@Mapper
public interface SysUserJobMapper extends BaseMapper<SysUserJob> {

    /**
     * 根据用户ID查询工作经历列表
     */
    @Select("SELECT * FROM sys_user_job WHERE user_id = #{userId} AND del_flag = '0' ORDER BY start_date DESC")
    List<SysUserJob> selectByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否有工作经历
     */
    @Select("SELECT COUNT(1) FROM sys_user_job WHERE user_id = #{userId} AND del_flag = '0'")
    int countByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID删除工作经历（逻辑删除）
     */
    @Update("UPDATE sys_user_job SET del_flag = '1' WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID批量删除工作经历（逻辑删除）
     */
    @Update("<script>" +
            "UPDATE sys_user_job SET del_flag = '1' WHERE user_id IN " +
            "<foreach item='item' index='index' collection='userIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteByUserIds(@Param("userIds") List<Long> userIds);

    /**
     * 根据工作经历ID查询
     */
    @Select("SELECT * FROM sys_user_job WHERE job_id = #{jobId} AND del_flag = '0' LIMIT 1")
    SysUserJob selectByJobId(@Param("jobId") Long jobId);

    /**
     * 逻辑删除工作经历
     */
    @Update("UPDATE sys_user_job SET del_flag = '1' WHERE job_id = #{jobId}")
    int deleteByJobId(@Param("jobId") Long jobId);
}

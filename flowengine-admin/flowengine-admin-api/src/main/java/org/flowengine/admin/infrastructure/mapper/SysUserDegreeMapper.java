package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysUserDegree;

import java.util.List;

/**
 * 用户学历信息Mapper接口
 */
@Mapper
public interface SysUserDegreeMapper extends BaseMapper<SysUserDegree> {

    /**
     * 根据用户ID查询学历列表
     */
    @Select("SELECT * FROM sys_user_degree WHERE user_id = #{userId} AND del_flag = '0' ORDER BY start_date DESC")
    List<SysUserDegree> selectByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否有学历信息
     */
    @Select("SELECT COUNT(1) FROM sys_user_degree WHERE user_id = #{userId} AND del_flag = '0'")
    int countByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID删除学历信息（逻辑删除）
     */
    @Update("UPDATE sys_user_degree SET del_flag = '1' WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID批量删除学历信息（逻辑删除）
     */
    @Update("<script>" +
            "UPDATE sys_user_degree SET del_flag = '1' WHERE user_id IN " +
            "<foreach item='item' index='index' collection='userIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteByUserIds(@Param("userIds") List<Long> userIds);

    /**
     * 根据学历ID查询
     */
    @Select("SELECT * FROM sys_user_degree WHERE degree_id = #{degreeId} AND del_flag = '0' LIMIT 1")
    SysUserDegree selectByDegreeId(@Param("degreeId") Long degreeId);

    /**
     * 逻辑删除学历信息
     */
    @Update("UPDATE sys_user_degree SET del_flag = '1' WHERE degree_id = #{degreeId}")
    int deleteByDegreeId(@Param("degreeId") Long degreeId);
}

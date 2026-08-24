package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysUserContact;

import java.util.List;

/**
 * 用户联系人Mapper接口
 */
@Mapper
public interface SysUserContactMapper extends BaseMapper<SysUserContact> {

    /**
     * 根据用户ID查询联系人列表
     */
    @Select("SELECT * FROM sys_user_contact WHERE user_id = #{userId} AND del_flag = '0' ORDER BY create_time DESC")
    List<SysUserContact> selectByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否有联系人
     */
    @Select("SELECT COUNT(1) FROM sys_user_contact WHERE user_id = #{userId} AND del_flag = '0'")
    int countByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID删除联系人（逻辑删除）
     */
    @Update("UPDATE sys_user_contact SET del_flag = '1' WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID批量删除联系人（逻辑删除）
     */
    @Update("<script>" +
            "UPDATE sys_user_contact SET del_flag = '1' WHERE user_id IN " +
            "<foreach item='item' index='index' collection='userIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteByUserIds(@Param("userIds") List<Long> userIds);

    /**
     * 根据联系人ID查询
     */
    @Select("SELECT * FROM sys_user_contact WHERE contact_id = #{contactId} AND del_flag = '0' LIMIT 1")
    SysUserContact selectByContactId(@Param("contactId") Long contactId);

    /**
     * 逻辑删除联系人
     */
    @Update("UPDATE sys_user_contact SET del_flag = '1' WHERE contact_id = #{contactId}")
    int deleteByContactId(@Param("contactId") Long contactId);
}

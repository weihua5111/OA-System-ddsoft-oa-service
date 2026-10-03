package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.PortalShortcutEntity;

import java.util.List;

/**
 * 门户快捷方式Mapper接口
 */
@Mapper
public interface PortalShortcutMapper extends BaseMapper<PortalShortcutEntity> {

    /**
     * 根据用户ID查询快捷方式
     */
    @Select("SELECT * FROM sys_portal_shortcut WHERE user_id = #{userId} AND del_flag = '0' ORDER BY sort_no")
    List<PortalShortcutEntity> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据ID查询快捷方式
     */
    @Select("SELECT * FROM sys_portal_shortcut WHERE id = #{id} AND del_flag = '0'")
    PortalShortcutEntity selectById(@Param("id") String id);

    /**
     * 新增快捷方式
     */
    @Update("<script>" +
            "INSERT INTO sys_portal_shortcut (id, user_id, name, icon, url, shortcut_type, external_app, " +
            "sort_no, status, create_by, create_time, update_by, update_time, del_flag) " +
            "VALUES (#{id}, #{userId}, #{name}, #{icon}, #{url}, #{shortcutType}, #{externalApp}, " +
            "#{sortNo}, #{status}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag})" +
            "</script>")
    int insertShortcut(PortalShortcutEntity shortcut);

    /**
     * 更新快捷方式
     */
    @Update("<script>" +
            "UPDATE sys_portal_shortcut SET name=#{name}, icon=#{icon}, url=#{url}, " +
            "shortcut_type=#{shortcutType}, external_app=#{externalApp}, sort_no=#{sortNo}, " +
            "status=#{status}, update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE id=#{id} AND del_flag='0'" +
            "</script>")
    int updateShortcut(PortalShortcutEntity shortcut);

    /**
     * 逻辑删除快捷方式
     */
    @Update("UPDATE sys_portal_shortcut SET del_flag = '1' WHERE id = #{id}")
    int deleteById(@Param("id") String id);

    /**
     * 批量删除快捷方式
     * 用 #{id} 而非 ${id}：foreach 展开后每一项都会走预编译占位符，
     * 用 ${} 拼接等于把外部传入的 id 原文拼进 IN 列表，id 为字符串时可闭合括号注入任意 SQL
     */
    @Update("UPDATE sys_portal_shortcut SET del_flag = '1' WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>")
    int deleteByIds(@Param("ids") List<String> ids);
}

package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.PortalUserLayoutEntity;

import java.util.List;

/**
 * 门户用户布局Mapper接口
 */
@Mapper
public interface PortalUserLayoutMapper extends BaseMapper<PortalUserLayoutEntity> {

    /**
     * 根据用户ID查询布局列表
     */
    @Select("SELECT * FROM sys_portal_user_layout WHERE user_id = #{userId} AND del_flag = '0' ORDER BY sort_no")
    List<PortalUserLayoutEntity> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID和布局类型查询
     */
    @Select("SELECT * FROM sys_portal_user_layout WHERE user_id = #{userId} AND layout_type = #{layoutType} AND del_flag = '0' ORDER BY sort_no")
    List<PortalUserLayoutEntity> selectByUserIdAndType(@Param("userId") Long userId, @Param("layoutType") String layoutType);

    /**
     * 根据ID查询布局
     */
    @Select("SELECT * FROM sys_portal_user_layout WHERE id = #{id} AND del_flag = '0'")
    PortalUserLayoutEntity selectById(@Param("id") String id);

    /**
     * 查询用户的默认布局
     */
    @Select("SELECT * FROM sys_portal_user_layout WHERE user_id = #{userId} AND is_default = '1' AND layout_type = #{layoutType} AND del_flag = '0'")
    PortalUserLayoutEntity selectDefaultLayout(@Param("userId") Long userId, @Param("layoutType") String layoutType);

    /**
     * 新增布局
     */
    @Update("<script>" +
            "INSERT INTO sys_portal_user_layout (id, user_id, layout_name, layout_type, layout_config, is_default, " +
            "status, sort_no, remark, create_by, create_time, update_by, update_time, del_flag) " +
            "VALUES (#{id}, #{userId}, #{layoutName}, #{layoutType}, #{layoutConfig}, #{isDefault}, " +
            "#{status}, #{sortNo}, #{remark}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag})" +
            "</script>")
    int insertLayout(PortalUserLayoutEntity layout);

    /**
     * 更新布局
     */
    @Update("<script>" +
            "UPDATE sys_portal_user_layout SET layout_name=#{layoutName}, layout_type=#{layoutType}, " +
            "layout_config=#{layoutConfig}, is_default=#{isDefault}, status=#{status}, " +
            "sort_no=#{sortNo}, remark=#{remark}, update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE id=#{id} AND del_flag='0'" +
            "</script>")
    int updateLayout(PortalUserLayoutEntity layout);

    /**
     * 快速更新布局配置
     */
    @Update("UPDATE sys_portal_user_layout SET layout_config = #{layoutConfig}, update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id}")
    int updateLayoutConfig(@Param("id") String id, @Param("layoutConfig") String layoutConfig,
                          @Param("updateBy") String updateBy, @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 逻辑删除布局
     */
    @Update("UPDATE sys_portal_user_layout SET del_flag = '1' WHERE id = #{id}")
    int deleteById(@Param("id") String id);

    /**
     * 设置用户的默认布局
     */
    @Update("UPDATE sys_portal_user_layout SET is_default = '0' WHERE user_id = #{userId} AND layout_type = #{layoutType} AND del_flag = '0'")
    int clearDefaultLayout(@Param("userId") Long userId, @Param("layoutType") String layoutType);

    /**
     * 设置单个布局为默认
     */
    @Update("UPDATE sys_portal_user_layout SET is_default = '1', update_time = NOW() WHERE id = #{id}")
    int setAsDefault(@Param("id") String id);
}

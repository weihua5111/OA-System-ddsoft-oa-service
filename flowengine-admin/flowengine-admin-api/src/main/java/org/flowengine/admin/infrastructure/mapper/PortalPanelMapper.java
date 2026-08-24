package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.PortalPanelEntity;

import java.util.List;

/**
 * 门户面板Mapper接口
 */
@Mapper
public interface PortalPanelMapper extends BaseMapper<PortalPanelEntity> {

    /**
     * 查询所有未删除的面板
     */
    @Select("SELECT * FROM sys_portal_panel WHERE del_flag = '0' ORDER BY sort_no")
    List<PortalPanelEntity> selectAllPanels();

    /**
     * 查询所有启用的面板
     */
    @Select("SELECT * FROM sys_portal_panel WHERE del_flag = '0' AND status = '0' ORDER BY sort_no")
    List<PortalPanelEntity> selectEnabledPanels();

    /**
     * 根据面板编码查询
     */
    @Select("SELECT * FROM sys_portal_panel WHERE panel_code = #{panelCode} AND del_flag = '0'")
    PortalPanelEntity selectByPanelCode(@Param("panelCode") String panelCode);

    /**
     * 根据分类查询面板
     */
    @Select("SELECT * FROM sys_portal_panel WHERE category = #{category} AND del_flag = '0' AND status = '0' ORDER BY sort_no")
    List<PortalPanelEntity> selectByCategory(@Param("category") String category);

    /**
     * 根据ID查询面板
     */
    @Select("SELECT * FROM sys_portal_panel WHERE id = #{id} AND del_flag = '0'")
    PortalPanelEntity selectById(@Param("id") String id);

    /**
     * 新增面板
     */
    @Update("<script>" +
            "INSERT INTO sys_portal_panel (id, panel_code, panel_name, panel_type, category, icon, description, " +
            "config_json, data_api, component_path, sort_no, status, user_configurable, default_span, default_height, " +
            "create_by, create_time, update_by, update_time, del_flag) " +
            "VALUES (#{id}, #{panelCode}, #{panelName}, #{panelType}, #{category}, #{icon}, #{description}, " +
            "#{configJson}, #{dataApi}, #{componentPath}, #{sortNo}, #{status}, #{userConfigurable}, #{defaultSpan}, #{defaultHeight}, " +
            "#{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag})" +
            "</script>")
    int insertPanel(PortalPanelEntity panel);

    /**
     * 更新面板
     */
    @Update("<script>" +
            "UPDATE sys_portal_panel SET panel_name=#{panelName}, panel_type=#{panelType}, category=#{category}, " +
            "icon=#{icon}, description=#{description}, config_json=#{configJson}, data_api=#{dataApi}, " +
            "component_path=#{componentPath}, sort_no=#{sortNo}, status=#{status}, " +
            "user_configurable=#{userConfigurable}, default_span=#{defaultSpan}, default_height=#{defaultHeight}, " +
            "update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE id=#{id} AND del_flag='0'" +
            "</script>")
    int updatePanel(PortalPanelEntity panel);

    /**
     * 逻辑删除面板
     */
    @Update("UPDATE sys_portal_panel SET del_flag = '1' WHERE id = #{id}")
    int deleteById(@Param("id") String id);

    /**
     * 更新面板状态
     */
    @Update("UPDATE sys_portal_panel SET status = #{status}, update_time = NOW() WHERE id = #{id}")
    int updateStatus(@Param("id") String id, @Param("status") String status);

    /**
     * 检查面板编码是否存在
     */
    @Select("SELECT COUNT(*) FROM sys_portal_panel WHERE panel_code = #{panelCode} AND del_flag = '0'")
    int countByPanelCode(@Param("panelCode") String panelCode);
}

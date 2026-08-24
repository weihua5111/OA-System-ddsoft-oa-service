package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.portal.persistence.DesktopConfigPO;

import java.util.List;

/**
 * 桌面配置Mapper接口
 */
@Mapper
public interface DesktopConfigMapper extends BaseMapper<DesktopConfigPO> {

    /**
     * 查询用户指定类型的配置列表
     */
    @Select("SELECT * FROM fe_desktop_config WHERE user_id = #{userId} AND config_type = #{configType} AND status = 1 ORDER BY sort_order ASC")
    List<DesktopConfigPO> selectByUserIdAndType(@Param("userId") String userId, @Param("configType") Integer configType);

    /**
     * 查询用户默认配置
     */
    @Select("SELECT * FROM fe_desktop_config WHERE user_id = #{userId} AND config_type = #{configType} AND is_default = 1 AND status = 1 LIMIT 1")
    DesktopConfigPO selectDefaultByUserIdAndType(@Param("userId") String userId, @Param("configType") Integer configType);

    /**
     * 查询公共配置
     */
    @Select("SELECT * FROM fe_desktop_config WHERE user_id IS NULL AND config_type = #{configType} AND status = 1 ORDER BY sort_order ASC")
    List<DesktopConfigPO> selectPublicByType(@Param("configType") Integer configType);

    /**
     * 取消用户的默认配置
     */
    @Update("UPDATE fe_desktop_config SET is_default = 0 WHERE user_id = #{userId} AND config_type = #{configType}")
    int clearDefaultByUserIdAndType(@Param("userId") String userId, @Param("configType") Integer configType);

    /**
     * 根据ID和用户ID查询
     */
    @Select("SELECT * FROM fe_desktop_config WHERE id = #{id} AND (user_id = #{userId} OR user_id IS NULL)")
    DesktopConfigPO selectByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);
}

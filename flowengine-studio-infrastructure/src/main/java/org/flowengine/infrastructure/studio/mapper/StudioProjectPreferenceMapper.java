package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.studio.persistence.StudioProjectPreferencePO;

import java.util.List;

/**
 * Studio 项目级偏好 Mapper
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Mapper
public interface StudioProjectPreferenceMapper extends BaseMapper<StudioProjectPreferencePO> {

    /**
     * 原子批量保存：存在（del_flag='0'）则覆盖 value，否则新增。
     * <p>
     * 20261219-chenweihua：整批走一条多值 INSERT，与用户偏好同一口径
     * （见 {@link StudioUserPreferenceMapper#saveBatch}）。
     * <p>
     * 同批内 (project_id, preference_key) 必须唯一，由调用方去重保证。
     */
    @Insert("<script>" +
            "INSERT INTO studio_project_preference (id, project_id, preference_key, preference_value, create_by, create_time, update_by, update_time, del_flag) VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.id}, #{item.projectId}, #{item.preferenceKey}, #{item.preferenceValue}, #{item.createBy}, #{item.createTime}, #{item.updateBy}, #{item.updateTime}, #{item.delFlag})" +
            "</foreach>" +
            " ON CONFLICT (project_id, preference_key) WHERE del_flag = '0' DO UPDATE SET " +
            "preference_value = EXCLUDED.preference_value, update_by = EXCLUDED.update_by, update_time = EXCLUDED.update_time" +
            "</script>")
    int saveBatch(@Param("list") List<StudioProjectPreferencePO> list);
}

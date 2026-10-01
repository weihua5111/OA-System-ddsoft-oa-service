package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioUserPreference;

/**
 * Studio 用户偏好 Mapper
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Mapper
public interface StudioUserPreferenceMapper extends BaseMapper<StudioUserPreference> {

    /**
     * 原子保存：存在（del_flag='0'）则覆盖 value，否则新增。
     * <p>
     * 20260930-chenweihua：用 PostgreSQL ON CONFLICT 替代「先查后写」，
     * 消除并发双写导致的唯一索引冲突，且写路径由 2 次往返降为 1 次。
     * 逻辑删除行（del_flag='1'）不参与部分唯一索引，冲突不命中时照常插新行，
     * 与「删除后可重建同键」的既有语义等价。
     */
    @Insert("INSERT INTO studio_user_preference (id, user_id, preference_key, preference_value, create_by, create_time, update_by, update_time, del_flag) " +
            "VALUES (#{id}, #{userId}, #{preferenceKey}, #{preferenceValue}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}) " +
            "ON CONFLICT (user_id, preference_key) WHERE del_flag = '0' DO UPDATE SET " +
            "preference_value = EXCLUDED.preference_value, update_by = EXCLUDED.update_by, update_time = EXCLUDED.update_time")
    int save(StudioUserPreference entity);
}
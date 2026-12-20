package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.studio.persistence.StudioUserPreferencePO;

import java.util.List;

/**
 * Studio 用户偏好 Mapper
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Mapper
public interface StudioUserPreferenceMapper extends BaseMapper<StudioUserPreferencePO> {

    /**
     * 原子批量保存：存在（del_flag='0'）则覆盖 value，否则新增。
     * <p>
     * 20261219-chenweihua：整批走一条多值 INSERT。原先逐键单条 upsert，
     * 一次批量保存就是 N 次往返——慢日志里该接口每次固定 26~27 条 SQL、
     * SQL 累计占耗时 75%，而表里总共才 31 行。
     * <p>
     * ON CONFLICT 仍由 PostgreSQL 保证并发安全。逻辑删除行（del_flag='1'）不参与
     * 部分唯一索引，冲突不命中时照常插新行，与「删除后可重建同键」的既有语义等价。
     * <p>
     * 同批内 (user_id, preference_key) 必须唯一：重复键会让 PG 抛
     * "ON CONFLICT DO UPDATE command cannot affect row a second time"，由调用方去重保证。
     */
    @Insert("<script>" +
            "INSERT INTO studio_user_preference (id, user_id, preference_key, preference_value, create_by, create_time, update_by, update_time, del_flag) VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.id}, #{item.userId}, #{item.preferenceKey}, #{item.preferenceValue}, #{item.createBy}, #{item.createTime}, #{item.updateBy}, #{item.updateTime}, #{item.delFlag})" +
            "</foreach>" +
            " ON CONFLICT (user_id, preference_key) WHERE del_flag = '0' DO UPDATE SET " +
            "preference_value = EXCLUDED.preference_value, update_by = EXCLUDED.update_by, update_time = EXCLUDED.update_time" +
            "</script>")
    int saveBatch(@Param("list") List<StudioUserPreferencePO> list);
}

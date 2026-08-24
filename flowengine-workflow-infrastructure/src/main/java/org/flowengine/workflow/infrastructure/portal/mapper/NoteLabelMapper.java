package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteLabelPO;

import java.util.List;

/**
 * 笔记标签Mapper接口
 */
@Mapper
public interface NoteLabelMapper extends BaseMapper<NoteLabelPO> {

    /**
     * 查询用户所有标签（按排序值升序）
     */
    @Select("SELECT id, name, color, icon, user_id, sort_order, use_count, create_time, update_time FROM fe_note_label WHERE user_id = #{userId} OR user_id IS NULL ORDER BY sort_order ASC")
    List<NoteLabelPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询系统默认标签
     */
    @Select("SELECT id, name, color, icon, user_id, sort_order, use_count, create_time, update_time FROM fe_note_label WHERE user_id IS NULL ORDER BY sort_order ASC")
    List<NoteLabelPO> selectSystemLabels();

    /**
     * 根据ID查询标签
     */
    @Select("SELECT id, name, color, icon, user_id, sort_order, use_count, create_time, update_time FROM fe_note_label WHERE id = #{id}")
    NoteLabelPO selectById(@Param("id") Long id);

    /**
     * 检查标签名称是否已存在
     */
    @Select("SELECT COUNT(*) FROM fe_note_label WHERE user_id = #{userId} AND name = #{name}")
    int countByUserIdAndName(@Param("userId") String userId, @Param("name") String name);

    /**
     * 删除标签
     */
    @Delete("DELETE FROM fe_note_label WHERE id = #{id} AND user_id = #{userId}")
    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);
}

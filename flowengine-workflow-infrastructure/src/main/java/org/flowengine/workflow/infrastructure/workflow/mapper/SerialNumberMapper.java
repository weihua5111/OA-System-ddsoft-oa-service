package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberPO;

import java.util.List;

/**
 * 序号配置 Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface SerialNumberMapper extends BaseMapper<SerialNumberPO> {

    /**
     * 根据流程定义ID查询
     *
     * @param definitionId 流程定义ID
     * @return 序号配置PO
     */
    @Select("SELECT id, definition_id, prefix, format_type, date_format, sequence_length, " +
            "       number_template, current_sequence, start_value, step, max_value, " +
            "       is_enabled, reset_type, work_name_expression, del_flag, " +
            "       create_by, create_time, update_by, update_time, remark " +
            "FROM fe_wf_serial_number " +
            "WHERE definition_id = #{definitionId} " +
            "  AND (del_flag = 0 OR del_flag IS NULL) " +
            "LIMIT 1")
    SerialNumberPO selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 查询所有启用的序号配置
     *
     * @return 序号配置列表
     */
    @Select("SELECT id, definition_id, prefix, format_type, date_format, sequence_length, " +
            "       number_template, current_sequence, start_value, step, max_value, " +
            "       is_enabled, reset_type, work_name_expression, del_flag, " +
            "       create_by, create_time, update_by, update_time, remark " +
            "FROM fe_wf_serial_number " +
            "WHERE is_enabled = TRUE " +
            "  AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY update_time DESC")
    List<SerialNumberPO> selectAllEnabled();

    /**
     * 批量查询
     *
     * @param definitionIds 流程定义ID列表
     * @return 序号配置列表
     */
    List<SerialNumberPO> selectByDefinitionIds(@Param("definitionIds") List<String> definitionIds);

    /**
     * 使用乐观锁更新序列值
     * <p>
     * CAS 语义：仅当库里的 current_sequence 仍等于 oldValue 时才写入 newValue，
     * 影响行数为 0 即表示被其他线程抢先改过，调用方据此重试。
     * </p>
     * <p>
     * current_sequence 允许为 NULL（尚未分配过序号），此时用 COALESCE 当 0 比对，
     * 否则首次分配永远匹配不上、乐观锁会一直失败。
     * </p>
     *
     * @param configId  配置ID
     * @param oldValue  旧值(用于乐观锁)
     * @param newValue  新值
     * @return 更新行数
     */
    @Update("UPDATE fe_wf_serial_number " +
            "SET current_sequence = #{newValue}, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{configId} " +
            "  AND COALESCE(current_sequence, 0) = #{oldValue} " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    int updateSequenceWithOptimisticLock(
            @Param("configId") Long configId,
            @Param("oldValue") Long oldValue,
            @Param("newValue") Long newValue);

    /**
     * 递增序列值
     *
     * @param id   配置ID
     * @param step 步长
     * @return 更新行数
     */
    int incrementSequence(@Param("id") Long id, @Param("step") Integer step);

    /**
     * 重置序列值
     *
     * @param id 配置ID
     * @return 更新行数
     */
    int resetSequence(@Param("id") Long id);

    /**
     * 更新启用状态
     *
     * @param id        配置ID
     * @param isEnabled 是否启用
     * @return 更新行数
     */
    int updateEnabledStatus(@Param("id") Long id, @Param("isEnabled") Boolean isEnabled);

    /**
     * 根据流程定义ID删除 (逻辑删除)
     *
     * @param definitionId 流程定义ID
     * @return 删除行数
     */
    int deleteByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 检查配置是否存在
     *
     * @param definitionId 流程定义ID
     * @return 是否存在
     */
    @Select("SELECT COUNT(1) > 0 FROM fe_wf_serial_number " +
            "WHERE definition_id = #{definitionId} " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    boolean existsByDefinitionId(@Param("definitionId") String definitionId);
}

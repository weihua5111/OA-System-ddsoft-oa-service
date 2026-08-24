package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.UpdateProvider;
import org.apache.ibatis.builder.annotation.ProviderMethodResolver;
import org.apache.ibatis.jdbc.SQL;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberRecordPO;

/**
 * 序号记录 Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface SerialNumberRecordMapper extends BaseMapper<SerialNumberRecordPO> {

    /**
     * 根据流程定义ID和周期标识查询记录
     *
     * @param definitionId 流程定义ID
     * @param periodKey    周期标识
     * @return 记录PO
     */
    @Select("SELECT id, definition_id, period_key, current_value, max_value, " +
            "       del_flag, create_time, update_time, remark " +
            "FROM fe_wf_serial_record " +
            "WHERE definition_id = #{definitionId} " +
            "  AND period_key = #{periodKey} " +
            "  AND (del_flag = 0 OR del_flag IS NULL) " +
            "LIMIT 1")
    SerialNumberRecordPO selectByDefinitionIdAndPeriod(
            @Param("definitionId") String definitionId,
            @Param("periodKey") String periodKey);

    /**
     * 使用乐观锁更新序列值
     *
     * @param id           记录ID
     * @param oldValue     旧值(用于乐观锁)
     * @param newValue     新值
     * @return 更新行数
     */
    @Update("UPDATE fe_wf_serial_record " +
            "SET current_value = #{newValue}, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id} AND current_value = #{oldValue} " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    int updateSequenceWithOptimisticLock(
            @Param("id") Long id,
            @Param("oldValue") Long oldValue,
            @Param("newValue") Long newValue);

    /**
     * 递增序列值
     *
     * @param id 记录ID
     * @return 更新行数
     */
    @Update("UPDATE fe_wf_serial_record " +
            "SET current_value = current_value + 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    int incrementSequence(@Param("id") Long id);

    /**
     * 根据流程定义ID删除记录 (逻辑删除)
     *
     * @param definitionId 流程定义ID
     * @return 删除行数
     */
    @Update("UPDATE fe_wf_serial_record " +
            "SET del_flag = 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL)")
    int deleteByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 重置周期序列值
     *
     * @param definitionId 流程定义ID
     * @param periodKey    周期标识
     * @return 更新行数
     */
    @Update("UPDATE fe_wf_serial_record " +
            "SET current_value = 0, update_time = CURRENT_TIMESTAMP " +
            "WHERE definition_id = #{definitionId} AND period_key = #{periodKey} " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    int resetSequence(
            @Param("definitionId") String definitionId,
            @Param("periodKey") String periodKey);
}

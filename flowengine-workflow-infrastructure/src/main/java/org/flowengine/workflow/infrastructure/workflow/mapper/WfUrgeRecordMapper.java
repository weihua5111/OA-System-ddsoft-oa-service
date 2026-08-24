package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 催办记录Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface WfUrgeRecordMapper extends BaseMapper<WfUrgeRecordPO> {

    /**
     * 根据流程实例ID查询催办记录
     */
    List<WfUrgeRecordPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据催办人ID查询催办记录列表
     */
    List<WfUrgeRecordPO> selectByUrgeUserId(@Param("urgeUserId") String urgeUserId);

    /**
     * 根据被催办人ID查询催办记录列表
     */
    List<WfUrgeRecordPO> selectByTargetUserId(@Param("targetUserId") String targetUserId);

    /**
     * 统计催办人催办实例次数
     */
    int countByInstIdAndUrgeUserAfterTime(
            @Param("instId") String instId,
            @Param("urgeUserId") String urgeUserId,
            @Param("afterTime") LocalDateTime afterTime);

    /**
     * 统计催办人催办指定用户次数
     */
    int countByInstIdAndUrgeUserAndTargetUserAfterTime(
            @Param("instId") String instId,
            @Param("urgeUserId") String urgeUserId,
            @Param("targetUserId") String targetUserId,
            @Param("afterTime") LocalDateTime afterTime);

    /**
     * 查询最近的催办记录
     */
    List<WfUrgeRecordPO> selectRecentByInstId(
            @Param("instId") String instId,
            @Param("limit") int limit);

    /**
     * 根据通知ID查询催办记录
     */
    WfUrgeRecordPO selectByNotifyId(@Param("notifyId") String notifyId);

    /**
     * 物理删除：根据 instId 删除该实例所有催办记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_urge_record WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有催办记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_urge_record WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}

package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstinfoUeditorStampPO;
import java.util.List;

/**
 * 文档编辑器印章Mapper - 对应 fe_wf_instinfo_ueditor_stamp 表
 */
@Mapper
public interface InstinfoUeditorStampMapper extends BaseMapper<InstinfoUeditorStampPO> {

    /**
     * 根据实例ID获取印章列表
     */
    List<InstinfoUeditorStampPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID和步骤ID获取印章列表
     */
    List<InstinfoUeditorStampPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 根据实例ID和对象ID获取印章列表
     */
    List<InstinfoUeditorStampPO> selectByInstIdAndObjectId(
            @Param("instId") String instId,
            @Param("objectId") String objectId,
            @Param("mainKeyId") String mainKeyId);

    /**
     * 删除印章记录
     */
    int deleteById(@Param("id") Long id);

    /**
     * 物理删除：根据 instId 删除该实例所有印章记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_instinfo_ueditor_stamp WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有印章记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_instinfo_ueditor_stamp WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}

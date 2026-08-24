package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstinfoUeditorLogPO;
import java.util.List;

/**
 * 文档编辑器审阅记录Mapper - 对应 fe_wf_instinfo_ueditor_log 表
 */
@Mapper
public interface InstinfoUeditorLogMapper extends BaseMapper<InstinfoUeditorLogPO> {

    /**
     * 根据实例ID获取审阅记录
     */
    List<InstinfoUeditorLogPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID和模板ID获取审阅记录
     */
    List<InstinfoUeditorLogPO> selectByInstIdAndTemplateId(@Param("instId") String instId, @Param("templateId") String templateId);
}

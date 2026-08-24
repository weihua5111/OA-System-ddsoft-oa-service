package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstinfoUeditorPO;
import java.util.List;

/**
 * 文档编辑器Mapper - 对应 fe_wf_instinfo_ueditor 表
 */
@Mapper
public interface InstinfoUeditorMapper extends BaseMapper<InstinfoUeditorPO> {

    /**
     * 根据实例ID获取编辑器内容列表
     */
    List<InstinfoUeditorPO> selectByInstId(@Param("instId") String instId, @Param("objectId") String objectId);

    /**
     * 根据主键ID获取编辑器内容
     */
    InstinfoUeditorPO selectByMainKeyId(@Param("instId") String instId, @Param("objectId") String objectId, @Param("mainKeyId") String mainKeyId);

    /**
     * 获取最新版本的编辑器内容
     */
    InstinfoUeditorPO selectLatestByInstId(@Param("instId") String instId, @Param("objectId") String objectId);

    /**
     * 获取指定版本的编辑器内容
     */
    InstinfoUeditorPO selectByVersion(@Param("instId") String instId, @Param("objectId") String objectId, @Param("version") Integer version);

    /**
     * 获取默认编辑器内容
     */
    InstinfoUeditorPO selectDefaultByInstId(@Param("instId") String instId, @Param("objectId") String objectId);
}

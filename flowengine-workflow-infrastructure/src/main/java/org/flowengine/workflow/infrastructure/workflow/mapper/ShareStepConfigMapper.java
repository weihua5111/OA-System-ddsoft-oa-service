package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.ShareStepConfigPO;

import java.util.List;

/**
 * 共享步骤配置Mapper接口
 */
@Mapper
public interface ShareStepConfigMapper extends BaseMapper<ShareStepConfigPO> {

    /**
     * 根据用户ID查询共享配置
     */
    List<ShareStepConfigPO> selectByUserId(@Param("userId") Long userId);

    /**
     * 查询公开的共享配置
     */
    List<ShareStepConfigPO> selectPublicConfigs();

    /**
     * 根据流程ID查询共享配置
     */
    List<ShareStepConfigPO> selectByProcId(@Param("procId") String procId);

    /**
     * 查询公开的共享配置列表
     */
    List<ShareStepConfigPO> selectPublicList();
}

package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import java.util.List;

/**
 * 外部系统配置Mapper - 高性能设计
 */
@Mapper
public interface ExternalConfigMapper extends BaseMapper<ExternalConfigPO> {

    /**
     * 根据外部系统标识查询
     */
    @Select("SELECT config_id, external_system, api_key, callback_url, auth_type, allowed_proc_ids, " +
            "enabled, create_time, update_time, create_by, update_by FROM oa_external_config " +
            "WHERE external_system = #{system} AND enabled = 1")
    ExternalConfigPO selectBySystem(@Param("system") String system);

    /**
     * 根据APIKey查询
     */
    @Select("SELECT config_id, external_system, api_key, callback_url, auth_type, allowed_proc_ids, " +
            "enabled, create_time, update_time, create_by, update_by FROM oa_external_config " +
            "WHERE api_key = #{apiKey} AND enabled = 1")
    ExternalConfigPO selectByApiKey(@Param("apiKey") String apiKey);

    /**
     * 获取所有启用的配置
     */
    @Select("SELECT config_id, external_system, api_key, callback_url, auth_type, allowed_proc_ids, " +
            "enabled, create_time, update_time, create_by, update_by FROM oa_external_config " +
            "WHERE enabled = 1 ORDER BY create_time DESC")
    List<ExternalConfigPO> selectAllEnabled();
}

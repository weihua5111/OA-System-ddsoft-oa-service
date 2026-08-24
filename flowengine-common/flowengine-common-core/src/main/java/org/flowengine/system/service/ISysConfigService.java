package org.flowengine.system.service;

import org.flowengine.system.domain.SysConfig;
import org.flowengine.system.domain.bo.SysConfigBo;

import java.util.List;

public interface ISysConfigService {

    SysConfig selectConfigById(Long configId);

    SysConfig selectConfigByKey(String configKey);

    List<SysConfig> selectConfigList(SysConfigBo config);

    int insertConfig(SysConfig config);

    int updateConfig(SysConfig config);

    int deleteConfigById(Long configId);
}

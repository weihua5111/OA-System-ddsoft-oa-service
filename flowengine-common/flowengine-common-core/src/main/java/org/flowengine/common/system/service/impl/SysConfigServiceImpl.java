package org.flowengine.common.system.service.impl;

import org.flowengine.common.system.domain.SysConfig;
import org.flowengine.common.system.domain.bo.SysConfigBo;
import org.flowengine.common.system.service.ISysConfigService;

import java.util.List;

/**
 * System config service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Config 服务桩实现，仅用于编译兼容性。
 * 实际的 Config 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SysConfigServiceImpl implements ISysConfigService {

    @Override
    public SysConfig selectConfigById(Long configId) {
        return null;
    }

    @Override
    public SysConfig selectConfigByKey(String configKey) {
        return null;
    }

    @Override
    public List<SysConfig> selectConfigList(SysConfigBo config) {
        return List.of();
    }

    @Override
    public int insertConfig(SysConfig config) {
        return 0;
    }

    @Override
    public int updateConfig(SysConfig config) {
        return 0;
    }

    @Override
    public int deleteConfigById(Long configId) {
        return 0;
    }
}

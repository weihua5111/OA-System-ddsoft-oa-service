package org.flowengine.common.system.service.impl;

import org.flowengine.common.system.domain.SysClient;
import org.flowengine.common.system.domain.bo.SysClientBo;
import org.flowengine.common.system.service.ISysClientService;

import java.util.List;

/**
 * System client service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Client 服务桩实现，仅用于编译兼容性。
 * 实际的 Client 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SysClientServiceImpl implements ISysClientService {

    @Override
    public SysClient selectClientById(Long clientId) {
        return null;
    }

    @Override
    public SysClient selectClientByKey(String clientKey) {
        return null;
    }

    @Override
    public List<SysClient> selectClientList(SysClientBo client) {
        return List.of();
    }

    @Override
    public int insertClient(SysClient client) {
        return 0;
    }

    @Override
    public int updateClient(SysClient client) {
        return 0;
    }

    @Override
    public int deleteClientById(Long clientId) {
        return 0;
    }
}

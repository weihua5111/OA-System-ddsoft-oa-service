package org.flowengine.common.system.service.impl;

import org.flowengine.common.system.domain.SysTenant;
import org.flowengine.common.system.domain.bo.SysTenantBo;
import org.flowengine.common.system.domain.vo.SysTenantVo;
import org.flowengine.common.system.service.ISysTenantService;

import java.util.ArrayList;
import java.util.List;

/**
 * System tenant service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Tenant 服务桩实现，仅用于编译兼容性。
 * 实际的 Tenant 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SysTenantServiceImpl implements ISysTenantService {

    @Override
    public SysTenant selectTenantById(Long tenantId) {
        return null;
    }

    @Override
    public SysTenant selectTenantByCode(String tenantCode) {
        return null;
    }

    @Override
    public List<SysTenant> selectTenantList(SysTenantBo tenant) {
        return List.of();
    }

    @Override
    public int insertTenant(SysTenant tenant) {
        return 0;
    }

    @Override
    public int updateTenant(SysTenant tenant) {
        return 0;
    }

    @Override
    public int deleteTenantById(Long tenantId) {
        return 0;
    }

    @Override
    public void checkTenant(String tenantId) {
        // Stub implementation - actual check delegated to dromara service at runtime
    }

    @Override
    public SysTenantVo queryByTenantId(String tenantId) {
        return null;
    }

    @Override
    public List<SysTenantVo> queryList() {
        return new ArrayList<>();
    }

    @Override
    public List<SysTenantVo> queryList(SysTenantBo bo) {
        return new ArrayList<>();
    }
}

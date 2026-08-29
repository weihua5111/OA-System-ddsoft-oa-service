package org.flowengine.common.system.service;

import org.flowengine.common.system.domain.SysTenant;
import org.flowengine.common.system.domain.bo.SysTenantBo;
import org.flowengine.common.system.domain.vo.SysTenantVo;

import java.util.List;

public interface ISysTenantService {

    SysTenant selectTenantById(Long tenantId);

    SysTenant selectTenantByCode(String tenantCode);

    List<SysTenant> selectTenantList(SysTenantBo tenant);

    int insertTenant(SysTenant tenant);

    int updateTenant(SysTenant tenant);

    int deleteTenantById(Long tenantId);

    /**
     * Check if tenant exists and is normal
     */
    void checkTenant(String tenantId);

    /**
     * Query tenant by tenant id
     */
    SysTenantVo queryByTenantId(String tenantId);

    /**
     * Query tenant list
     */
    List<SysTenantVo> queryList();

    /**
     * Query tenant list by BO
     */
    List<SysTenantVo> queryList(SysTenantBo bo);
}

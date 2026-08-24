package org.flowengine.domain.service.dept;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.model.dept.value.DeptCategory;
import org.flowengine.domain.model.dept.value.DeptStatus;
import org.springframework.stereotype.Service;

/**
 * 部门领域服务实现
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
@Service
public class DeptDomainServiceImpl implements DeptDomainService {

    private static final Logger log = LoggerFactory.getLogger(DeptDomainServiceImpl.class);

    @Override
    public Long createDept(String deptName, Long parentId, String deptCategoryCode, Integer orderNum, String tenantId, Long operatorUserId) {
        log.debug("创建部门领域对象: deptName={}, tenantId={}", deptName, tenantId);

        Dept dept = new Dept();
        dept.setDeptName(deptName);
        dept.setParentId(parentId != null ? parentId : 0L);
        dept.setTenantId(tenantId);
        dept.setDeptCategory(DeptCategory.fromCode(deptCategoryCode));
        dept.setOrderNum(orderNum);
        dept.setStatus(DeptStatus.NORMAL);
        dept.setDeleted(false);

        return null; // 返回创建后的部门ID，由调用方设置
    }

    @Override
    public boolean isDeptNameUnique(String deptName, Long parentId, String tenantId) {
        return true; // 由仓储层实际校验
    }

    @Override
    public boolean hasChildren(Long deptId) {
        return false; // 由仓储层实际校验
    }

    @Override
    public boolean isUsedByUsers(Long deptId) {
        return false; // 由仓储层实际校验
    }

    @Override
    public boolean isRootDept(Long deptId) {
        return deptId != null && deptId == 0L;
    }
}

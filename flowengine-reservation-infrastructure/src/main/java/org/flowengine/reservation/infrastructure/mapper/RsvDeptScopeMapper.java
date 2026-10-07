package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.po.SysDeptScopePO;

/**
 * 部门树只读 Mapper（数据权限用）。
 * 20261007-chenweihua：只 SELECT，预约域不写 sys_dept 任何一个字段。
 * 部门是系统级主数据，业务模块改它属于越权，这里连更新方法都不声明，
 * 从 API 层面杜绝误写。
 */
public interface RsvDeptScopeMapper extends BaseMapper<SysDeptScopePO> {
}

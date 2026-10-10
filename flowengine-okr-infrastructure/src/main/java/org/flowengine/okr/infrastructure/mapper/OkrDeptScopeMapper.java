package org.flowengine.okr.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.okr.infrastructure.persistence.OkrDeptScopePO;

/**
 * 部门树只读 Mapper（数据权限用）。
 *
 * <p>20261010-chenweihua：只 SELECT，OKR 不写 sys_dept 任何一个字段。
 * 部门是系统级主数据，业务模块改它属于越权，这里连更新方法都不声明，
 * 从 API 层面杜绝误写。
 *
 * <p>注意包名必须在 {@code **.mapper} 下——这是仓库既有的 MyBatis 扫描约定，
 * 放错包会导致 Mapper 不被注册，启动时报「找不到 Bean」。
 */
public interface OkrDeptScopeMapper extends BaseMapper<OkrDeptScopePO> {
}

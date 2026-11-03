package org.flowengine.crm.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;

/**
 * 员工档案只读 Mapper（对应宿主 {@code sys_user} 表）。
 *
 * <p>20261031-chenweihua（BP-05a-2）：提成规则的入职年限要读员工档案，
 * 用 {@code BaseMapper} + 条件构造器实现，遵守 CRM 域「零裸 SQL」的约束。
 */
@Mapper
public interface SysUserProfileMapper extends BaseMapper<SysUserProfilePO> {
}

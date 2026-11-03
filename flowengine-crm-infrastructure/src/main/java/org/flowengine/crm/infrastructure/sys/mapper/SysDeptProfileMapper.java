package org.flowengine.crm.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.infrastructure.sys.persistence.SysDeptProfilePO;

/**
 * 部门档案只读 Mapper（对应宿主 {@code sys_dept} 表）。
 *
 * <p>20261031-chenweihua（BP-05a-2）：提成页要显示员工所属部门的名称。
 */
@Mapper
public interface SysDeptProfileMapper extends BaseMapper<SysDeptProfilePO> {
}

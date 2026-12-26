package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditSodRolePairDO;

/** audit_sod_role_pair 数据访问。 */
@Mapper
public interface AuditSodRolePairMapper extends BaseMapper<AuditSodRolePairDO> {
}

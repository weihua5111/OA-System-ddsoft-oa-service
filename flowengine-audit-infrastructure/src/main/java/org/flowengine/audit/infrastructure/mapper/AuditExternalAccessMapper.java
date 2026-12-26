package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditExternalAccessDO;

/** audit_external_access 数据访问。 */
@Mapper
public interface AuditExternalAccessMapper extends BaseMapper<AuditExternalAccessDO> {
}

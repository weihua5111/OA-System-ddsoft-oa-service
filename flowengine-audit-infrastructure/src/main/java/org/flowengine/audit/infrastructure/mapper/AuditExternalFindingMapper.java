package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditExternalFindingDO;

/** audit_external_finding 数据访问。 */
@Mapper
public interface AuditExternalFindingMapper extends BaseMapper<AuditExternalFindingDO> {
}

package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditCertificationDO;

/** audit_certification 数据访问。 */
@Mapper
public interface AuditCertificationMapper extends BaseMapper<AuditCertificationDO> {
}

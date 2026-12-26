package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditCertControlDO;

/** audit_cert_control 数据访问。 */
@Mapper
public interface AuditCertControlMapper extends BaseMapper<AuditCertControlDO> {
}

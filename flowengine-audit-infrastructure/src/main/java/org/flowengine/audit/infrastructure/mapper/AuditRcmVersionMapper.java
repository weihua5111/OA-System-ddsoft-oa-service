package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditRcmVersionDO;

/** audit_rcm_version 数据访问。 */
@Mapper
public interface AuditRcmVersionMapper extends BaseMapper<AuditRcmVersionDO> {
}
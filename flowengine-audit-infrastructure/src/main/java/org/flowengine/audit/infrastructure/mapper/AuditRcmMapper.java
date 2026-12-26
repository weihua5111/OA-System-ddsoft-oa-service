package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditRcmDO;

/** audit_rcm 数据访问。 */
@Mapper
public interface AuditRcmMapper extends BaseMapper<AuditRcmDO> {
}
package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaResponseDO;

/** audit_csa_response 数据访问。 */
@Mapper
public interface AuditCsaResponseMapper extends BaseMapper<AuditCsaResponseDO> {
}

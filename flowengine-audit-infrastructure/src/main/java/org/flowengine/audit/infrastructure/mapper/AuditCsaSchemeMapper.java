package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaSchemeDO;

/** audit_csa_scheme 数据访问。 */
@Mapper
public interface AuditCsaSchemeMapper extends BaseMapper<AuditCsaSchemeDO> {
}

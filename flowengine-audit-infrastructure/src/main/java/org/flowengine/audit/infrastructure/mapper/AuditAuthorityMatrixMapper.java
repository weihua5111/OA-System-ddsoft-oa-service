package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditAuthorityMatrixDO;

/** audit_authority_matrix 数据访问。 */
@Mapper
public interface AuditAuthorityMatrixMapper extends BaseMapper<AuditAuthorityMatrixDO> {
}

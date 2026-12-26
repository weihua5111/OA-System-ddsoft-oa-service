package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditPolicyDocDO;

/** audit_policy_doc 数据访问。 */
@Mapper
public interface AuditPolicyDocMapper extends BaseMapper<AuditPolicyDocDO> {
}

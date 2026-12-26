package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditPolicyProcessDO;

/** audit_policy_process 数据访问。 */
@Mapper
public interface AuditPolicyProcessMapper extends BaseMapper<AuditPolicyProcessDO> {
}

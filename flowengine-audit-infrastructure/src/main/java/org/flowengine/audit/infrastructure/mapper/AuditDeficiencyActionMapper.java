package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditDeficiencyActionDO;

/** audit_deficiency_action 数据访问。 */
@Mapper
public interface AuditDeficiencyActionMapper extends BaseMapper<AuditDeficiencyActionDO> {
}

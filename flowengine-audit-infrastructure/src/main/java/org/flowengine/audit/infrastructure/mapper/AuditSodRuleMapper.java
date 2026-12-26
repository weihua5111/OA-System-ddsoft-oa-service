package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditSodRuleDO;

/** audit_sod_rule 数据访问。 */
@Mapper
public interface AuditSodRuleMapper extends BaseMapper<AuditSodRuleDO> {
}

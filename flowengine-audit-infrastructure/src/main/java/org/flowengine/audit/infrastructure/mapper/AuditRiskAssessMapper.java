package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditRiskAssessDO;

/** audit_risk_assess 数据访问。 */
@Mapper
public interface AuditRiskAssessMapper extends BaseMapper<AuditRiskAssessDO> {
}
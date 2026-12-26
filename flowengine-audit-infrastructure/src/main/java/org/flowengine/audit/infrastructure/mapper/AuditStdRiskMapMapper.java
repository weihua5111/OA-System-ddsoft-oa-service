package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditStdRiskMapDO;

/** audit_std_risk_map 数据访问。 */
@Mapper
public interface AuditStdRiskMapMapper extends BaseMapper<AuditStdRiskMapDO> {
}

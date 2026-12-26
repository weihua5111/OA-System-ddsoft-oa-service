package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditRiskCategoryDO;

/** audit_risk_category 数据访问。 */
@Mapper
public interface AuditRiskCategoryMapper extends BaseMapper<AuditRiskCategoryDO> {
}
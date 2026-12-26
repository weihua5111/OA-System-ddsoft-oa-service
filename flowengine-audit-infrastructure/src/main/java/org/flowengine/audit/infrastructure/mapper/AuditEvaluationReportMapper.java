package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditEvaluationReportDO;

/** audit_evaluation_report 数据访问。 */
@Mapper
public interface AuditEvaluationReportMapper extends BaseMapper<AuditEvaluationReportDO> {
}

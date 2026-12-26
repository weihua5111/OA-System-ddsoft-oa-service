package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditEvaluationSectionDO;

/** audit_evaluation_section 数据访问。 */
@Mapper
public interface AuditEvaluationSectionMapper extends BaseMapper<AuditEvaluationSectionDO> {
}

package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaQuestionDO;

/** audit_csa_question 数据访问。 */
@Mapper
public interface AuditCsaQuestionMapper extends BaseMapper<AuditCsaQuestionDO> {
}

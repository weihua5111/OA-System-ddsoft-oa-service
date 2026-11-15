package org.flowengine.infrastructure.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.exam.domain.model.entity.ExamAuditLog;

/**
 * 考试管理-exam_audit_log Mapper（BaseMapper，无 XML）。
 */
@Mapper
public interface ExamAuditLogMapper extends BaseMapper<ExamAuditLog> {
}

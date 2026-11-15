package org.flowengine.infrastructure.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.exam.domain.model.entity.ExamCertificate;

/**
 * 考试管理-exam_certificate Mapper（BaseMapper，无 XML）。
 */
@Mapper
public interface ExamCertificateMapper extends BaseMapper<ExamCertificate> {
}

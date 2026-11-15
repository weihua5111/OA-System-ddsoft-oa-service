package org.flowengine.infrastructure.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.exam.domain.model.entity.ExamQuestion;

/**
 * 考试管理-exam_question Mapper（BaseMapper，无 XML）。
 */
@Mapper
public interface ExamQuestionMapper extends BaseMapper<ExamQuestion> {
}

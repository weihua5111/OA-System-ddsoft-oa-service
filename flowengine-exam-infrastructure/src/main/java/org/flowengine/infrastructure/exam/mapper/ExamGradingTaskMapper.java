package org.flowengine.infrastructure.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.exam.domain.model.entity.ExamGradingTask;

/**
 * 考试管理-exam_grading_task Mapper（BaseMapper，无 XML）。
 */
@Mapper
public interface ExamGradingTaskMapper extends BaseMapper<ExamGradingTask> {
}

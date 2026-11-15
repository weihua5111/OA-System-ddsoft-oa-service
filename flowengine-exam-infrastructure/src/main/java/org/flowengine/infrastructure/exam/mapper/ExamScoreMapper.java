package org.flowengine.infrastructure.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.exam.domain.model.entity.ExamScore;

/**
 * 考试管理-exam_score Mapper（BaseMapper，无 XML）。
 */
@Mapper
public interface ExamScoreMapper extends BaseMapper<ExamScore> {
}

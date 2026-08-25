package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportPO;

/**
 * 任务汇报 Mapper（B-P1-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskReportMapper extends BaseMapper<CollabTaskReportPO> {
}
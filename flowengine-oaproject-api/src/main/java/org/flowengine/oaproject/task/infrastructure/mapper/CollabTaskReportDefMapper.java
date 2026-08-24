package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportDefPO;

/**
 * 自定义报表定义 Mapper（B-P4-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskReportDefMapper extends BaseMapper<CollabTaskReportDefPO> {
}
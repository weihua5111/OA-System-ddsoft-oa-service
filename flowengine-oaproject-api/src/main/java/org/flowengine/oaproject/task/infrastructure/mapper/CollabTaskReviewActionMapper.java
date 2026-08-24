package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReviewActionPO;

/**
 * 汇报批阅整改动作 Mapper（B-P1-05 闭环：批阅→整改子任务/检查项）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskReviewActionMapper extends BaseMapper<CollabTaskReviewActionPO> {
}
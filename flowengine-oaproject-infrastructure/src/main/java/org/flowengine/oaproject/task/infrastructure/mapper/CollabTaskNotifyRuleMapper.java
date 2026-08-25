package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskNotifyRulePO;

/**
 * 通知规则 Mapper（B-P3-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskNotifyRuleMapper extends BaseMapper<CollabTaskNotifyRulePO> {
}
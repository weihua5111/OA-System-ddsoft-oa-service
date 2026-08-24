package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.admin.domain.model.business.entity.ImMsgRecallSetting;
import org.apache.ibatis.annotations.Mapper;

/** IM设置-可撤回 Mapper（逻辑删除由 @TableLogic 自动处理） */
@Mapper
public interface ImMsgRecallSettingMapper extends BaseMapper<ImMsgRecallSetting> {
}

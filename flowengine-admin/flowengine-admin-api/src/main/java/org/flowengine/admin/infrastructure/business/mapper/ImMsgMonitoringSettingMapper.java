package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.admin.domain.model.business.entity.ImMsgMonitoringSetting;
import org.apache.ibatis.annotations.Mapper;

/** IM设置-聊天监控 Mapper（逻辑删除由 @TableLogic 自动处理） */
@Mapper
public interface ImMsgMonitoringSettingMapper extends BaseMapper<ImMsgMonitoringSetting> {
}

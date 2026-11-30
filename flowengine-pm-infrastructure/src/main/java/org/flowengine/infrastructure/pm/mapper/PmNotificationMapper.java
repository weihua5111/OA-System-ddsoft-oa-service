package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.apache.ibatis.annotations.Mapper;

/** pm_notification Mapper（ */
@Mapper
public interface PmNotificationMapper extends BaseMapper<PmNotification> {
}

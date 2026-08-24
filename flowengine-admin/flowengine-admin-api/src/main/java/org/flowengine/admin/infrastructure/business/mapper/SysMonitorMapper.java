package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysMonitorAlert;
import org.flowengine.admin.domain.model.business.entity.SysMonitorCleanupHistory;
import org.flowengine.admin.domain.model.business.entity.SysMonitorConfig;

import java.util.List;

@Mapper
public interface SysMonitorMapper {

    SysMonitorConfig selectConfig();
    boolean saveConfig(SysMonitorConfig config);

    List<SysMonitorCleanupHistory> selectCleanupHistory();
    boolean saveCleanupHistory(SysMonitorCleanupHistory record);

    List<SysMonitorAlert> selectAlerts();
    List<SysMonitorAlert> selectUnresolvedAlerts();
    boolean saveAlert(SysMonitorAlert alert);
    boolean resolveAlert(Long id, String resolvedBy);
    boolean clearAllAlerts();
}

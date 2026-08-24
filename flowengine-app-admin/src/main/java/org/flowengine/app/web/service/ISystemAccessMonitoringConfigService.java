package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemAccessMonitoringConfigBo;
import org.flowengine.app.web.domain.vo.SystemAccessMonitoringConfigVo;

import java.util.List;

/**
 * 访问监控配置服务接口
 */
public interface ISystemAccessMonitoringConfigService {
    Long create(SystemAccessMonitoringConfigBo bo);
    boolean update(SystemAccessMonitoringConfigBo bo);
    boolean delete(Long id);
    SystemAccessMonitoringConfigVo get(Long id);
    List<SystemAccessMonitoringConfigVo> queryPage(SystemAccessMonitoringConfigBo bo);
    SystemAccessMonitoringConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemAccessMonitoringConfigBo bo);
    SystemAccessMonitoringConfigVo getCurrent();
}

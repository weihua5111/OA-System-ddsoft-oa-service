package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemFloatConfigBo;
import org.flowengine.app.web.domain.vo.SystemFloatConfigVo;

import java.util.List;

/**
 * 悬浮窗配置服务接口
 */
public interface ISystemFloatConfigService {
    Long create(SystemFloatConfigBo bo);
    boolean update(SystemFloatConfigBo bo);
    boolean delete(Long id);
    SystemFloatConfigVo get(Long id);
    List<SystemFloatConfigVo> queryPage(SystemFloatConfigBo bo);
    SystemFloatConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemFloatConfigBo bo);
    SystemFloatConfigVo getCurrent();
}

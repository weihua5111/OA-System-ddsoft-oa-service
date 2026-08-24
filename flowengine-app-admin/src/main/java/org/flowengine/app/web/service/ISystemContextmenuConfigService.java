package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemContextmenuConfigBo;
import org.flowengine.app.web.domain.vo.SystemContextmenuConfigVo;

import java.util.List;

/**
 * 右键菜单配置服务接口
 */
public interface ISystemContextmenuConfigService {
    Long create(SystemContextmenuConfigBo bo);
    boolean update(SystemContextmenuConfigBo bo);
    boolean delete(Long id);
    SystemContextmenuConfigVo get(Long id);
    List<SystemContextmenuConfigVo> queryPage(SystemContextmenuConfigBo bo);
    SystemContextmenuConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemContextmenuConfigBo bo);
    SystemContextmenuConfigVo getCurrent();
}

package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemBlacklistWhitelistConfigBo;
import org.flowengine.app.web.domain.vo.SystemBlacklistWhitelistConfigVo;

import java.util.List;

/**
 * 黑白名单配置服务接口
 */
public interface ISystemBlacklistWhitelistConfigService {
    Long create(SystemBlacklistWhitelistConfigBo bo);
    boolean update(SystemBlacklistWhitelistConfigBo bo);
    boolean delete(Long id);
    SystemBlacklistWhitelistConfigVo get(Long id);
    List<SystemBlacklistWhitelistConfigVo> queryPage(SystemBlacklistWhitelistConfigBo bo);
    SystemBlacklistWhitelistConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemBlacklistWhitelistConfigBo bo);
    SystemBlacklistWhitelistConfigVo getCurrent();
}

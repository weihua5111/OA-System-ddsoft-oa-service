package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemBasicConfigBo;
import org.flowengine.app.web.domain.vo.SystemBasicConfigVo;

import java.util.List;

/**
 * 基础配置服务接口
 */
public interface ISystemBasicConfigService {
    Long create(SystemBasicConfigBo bo);
    boolean update(SystemBasicConfigBo bo);
    boolean delete(Long id);
    SystemBasicConfigVo get(Long id);
    List<SystemBasicConfigVo> queryPage(SystemBasicConfigBo bo);
    SystemBasicConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemBasicConfigBo bo);
    SystemBasicConfigVo getCurrent();
}

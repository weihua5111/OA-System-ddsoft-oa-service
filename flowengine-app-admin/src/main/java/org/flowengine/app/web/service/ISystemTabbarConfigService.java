package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemTabbarConfigBo;
import org.flowengine.app.web.domain.vo.SystemTabbarConfigVo;
import java.util.List;

public interface ISystemTabbarConfigService {
    Long create(SystemTabbarConfigBo bo);
    boolean update(SystemTabbarConfigBo bo);
    boolean delete(Long id);
    SystemTabbarConfigVo get(Long id);
    List<SystemTabbarConfigVo> queryPage(SystemTabbarConfigBo bo);
    SystemTabbarConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemTabbarConfigBo bo);
    SystemTabbarConfigVo getCurrent();
}

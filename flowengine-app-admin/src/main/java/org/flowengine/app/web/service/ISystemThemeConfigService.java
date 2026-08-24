package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemThemeConfigBo;
import org.flowengine.app.web.domain.vo.SystemThemeConfigVo;
import java.util.List;

public interface ISystemThemeConfigService {
    Long create(SystemThemeConfigBo bo);
    boolean update(SystemThemeConfigBo bo);
    boolean delete(Long id);
    SystemThemeConfigVo get(Long id);
    List<SystemThemeConfigVo> queryPage(SystemThemeConfigBo bo);
    SystemThemeConfigVo getMatched(String userId, String deptId, String roleId);
    boolean saveOrUpdateForCurrentUser(SystemThemeConfigBo bo);
    SystemThemeConfigVo getCurrent();
    boolean deleteCurrent();
}

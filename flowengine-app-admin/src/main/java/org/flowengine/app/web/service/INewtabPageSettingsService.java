package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.NewtabPageSettingsBo;
import org.flowengine.app.web.domain.entity.NewtabPageSettings;
import org.flowengine.app.web.domain.vo.NewtabPageSettingsVo;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;

/**
 * 页面设置配置Service接口
 */
public interface INewtabPageSettingsService extends IService<NewtabPageSettings> {

    Long create(NewtabPageSettingsBo bo);
    boolean update(NewtabPageSettingsBo bo);
    boolean delete(Long id);
    NewtabPageSettingsVo getById(Long id);
    List<NewtabPageSettingsVo> queryPage(NewtabPageSettingsBo bo);
    NewtabPageSettingsVo getMatched();
}

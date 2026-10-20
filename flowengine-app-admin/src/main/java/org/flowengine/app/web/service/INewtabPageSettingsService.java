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

    /**
     * 保存或更新当前用户的个人页面设置（20261020-chenweihua 新增）。
     *
     * 背景：页面设置原本只有「管理员维护的全局配置」一条路，create/update 带管理员门禁，
     * get-matched 取的是 is_default 最大的一行（全局默认），普通用户在桌面端改页面设置
     * 只能改本机 localStorage，换台电脑就丢。这里补一条按用户键控的个人覆盖通道。
     */
    boolean saveOrUpdateForCurrentUser(NewtabPageSettingsBo bo);

    /**
     * 获取当前用户的个人页面设置；没有则返回 null（由调用方回退到全局默认）。
     */
    NewtabPageSettingsVo getCurrent();
}

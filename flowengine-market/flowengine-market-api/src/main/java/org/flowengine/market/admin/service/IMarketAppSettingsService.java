package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketAppSettingsBo;
import org.flowengine.market.admin.domain.entity.MarketAppSettings;
import org.flowengine.market.admin.domain.vo.MarketAppSettingsVo;

/**
 * 应用市场设置 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketAppSettingsService {

    /**
     * 分页查询应用市场设置列表
     */
    IPage<MarketAppSettings> queryPageList(MarketAppSettingsBo bo);

    /**
     * 获取应用市场设置详情
     */
    MarketAppSettings getById(String id);

    /**
     * 新增应用市场设置
     */
    Boolean insert(MarketAppSettingsBo bo);

    /**
     * 修改应用市场设置
     */
    Boolean update(MarketAppSettingsBo bo);

    /**
     * 删除应用市场设置
     */
    Boolean deleteById(String id);

    /**
     * 获取生效的应用市场配置
     */
    MarketAppSettings getActiveConfig(String marketType);

    /**
     * 发布应用市场
     */
    Boolean publish(String id);
}

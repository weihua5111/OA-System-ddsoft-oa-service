package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketLoginConfigBo;
import org.flowengine.market.admin.domain.entity.MarketLoginConfig;

import java.util.List;

/**
 * 登录配置 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketLoginConfigService {

    /**
     * 分页查询登录配置列表
     */
    IPage<MarketLoginConfig> queryPageList(MarketLoginConfigBo bo);

    /**
     * 查询登录配置列表(不分页)
     */
    List<MarketLoginConfig> queryList(MarketLoginConfigBo bo);

    /**
     * 获取登录配置详情
     */
    MarketLoginConfig getById(String id);

    /**
     * 新增登录配置
     */
    Boolean insert(MarketLoginConfigBo bo);

    /**
     * 修改登录配置
     */
    Boolean update(MarketLoginConfigBo bo);

    /**
     * 删除登录配置
     */
    Boolean deleteById(String id);

    /**
     * 批量删除登录配置
     */
    Boolean deleteByIds(List<String> ids);

    /**
     * 选择登录配置
     */
    Boolean chooseConfigs(String systemId, List<String> configIds);
}

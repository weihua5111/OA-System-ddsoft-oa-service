package org.flowengine.admin.application.market.service;

import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.vo.*;
import org.flowengine.common.result.PageResult;

import java.util.List;

/**
 * 应用市场-应用管理服务接口
 *
 * @author 陈伟华
 */
public interface IMarketAppService {

    /**
     * 分页查询应用列表
     */
    PageResult<MarketAppDetailVO> page(MarketAppPageDTO dto);

    /**
     * 获取应用详情
     */
    MarketAppDetailVO getById(Long id);

    /**
     * 创建应用
     */
    Long create(MarketAppCreateDTO dto);

    /**
     * 更新应用
     */
    boolean update(MarketAppUpdateDTO dto);

    /**
     * 删除应用
     */
    boolean delete(Long id);

    /**
     * 获取精品应用列表
     */
    List<MarketAppSimpleVO> getBoutiqueApps(Integer limit);

    /**
     * 获取推荐应用列表
     */
    List<MarketAppSimpleVO> getRecommendApps(Integer limit);

    /**
     * 搜索应用
     */
    List<MarketAppSimpleVO> search(String keyword, Integer limit);

    /**
     * 安装应用
     */
    boolean install(Long appId);

    /**
     * 卸载应用
     */
    boolean uninstall(Long appId);

    /**
     * 获取已安装应用列表
     */
    List<MarketAppSimpleVO> getInstalledApps();
}

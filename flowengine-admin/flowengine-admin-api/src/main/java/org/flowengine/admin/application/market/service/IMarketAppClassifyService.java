package org.flowengine.admin.application.market.service;

import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.vo.MarketAppClassifyTreeVO;

import java.util.List;

/**
 * 应用市场-应用分类管理服务接口
 *
 * @author 陈伟华
 */
public interface IMarketAppClassifyService {

    /**
     * 获取所有分类列表
     */
    List<MarketAppClassifyTreeVO> getList();

    /**
     * 获取显示的分类列表(启用状态)
     */
    List<MarketAppClassifyTreeVO> getShowList();

    /**
     * 获取分类树
     */
    List<MarketAppClassifyTreeVO> getTree();

    /**
     * 获取分类详情
     */
    MarketAppClassifyTreeVO getById(Long id);

    /**
     * 创建分类
     */
    Long create(MarketAppClassifyCreateDTO dto);

    /**
     * 更新分类
     */
    boolean update(MarketAppClassifyUpdateDTO dto);

    /**
     * 删除分类
     */
    boolean delete(Long id);
}

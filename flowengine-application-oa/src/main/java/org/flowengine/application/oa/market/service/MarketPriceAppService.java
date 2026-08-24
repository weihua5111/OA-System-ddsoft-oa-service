package org.flowengine.application.oa.market.service;

import org.flowengine.application.oa.market.dto.PriceCreateDTO;
import org.flowengine.application.oa.market.dto.PriceListResp;
import org.flowengine.application.oa.market.dto.PriceLogVO;
import org.flowengine.application.oa.market.dto.PriceQueryDTO;
import org.flowengine.application.oa.market.dto.PriceStatusDTO;
import org.flowengine.application.oa.market.dto.PriceVO;

import java.util.List;

/**
 * 市场产品价格应用服务接口
 *
 * @author 陈伟华
 */
public interface MarketPriceAppService {

    /**
     * 查询价格列表
     */
    PriceListResp listPrices(PriceQueryDTO query);

    /**
     * 获取价格详情
     */
    PriceVO getPriceDetail(Long id);

    /**
     * 创建/更新价格
     */
    Long createOrUpdatePrice(PriceCreateDTO dto, Long userId, String userName);

    /**
     * 删除价格
     */
    void deletePrice(Long id);

    /**
     * 复制价格
     */
    String copyPrice(Long id, Long userId, String userName);

    /**
     * 修改价格状态
     */
    void updatePriceStatus(PriceStatusDTO dto, Long userId, String userName);

    /**
     * 获取价格变更日志
     */
    List<PriceLogVO> getPriceLogList(Long priceId);
}

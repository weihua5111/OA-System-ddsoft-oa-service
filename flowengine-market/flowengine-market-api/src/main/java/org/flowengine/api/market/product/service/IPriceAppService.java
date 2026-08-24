package org.flowengine.api.market.product.service;

import org.flowengine.api.market.product.dto.*;

import java.util.List;

/**
 * 价格应用服务接口
 *
 * @author 陈伟华
 */
public interface IPriceAppService {

    /**
     * 查询价格列表
     */
    PriceListResp listPrices(PriceQueryDTO query);

    /**
     * 获取价格详情
     */
    PriceDTO getPriceDetail(String id);

    /**
     * 创建价格
     */
    String createPrice(PriceCreateDTO dto);

    /**
     * 更新价格
     */
    void updatePrice(PriceUpdateDTO dto);

    /**
     * 删除价格
     */
    void deletePrice(String id);

    /**
     * 批量删除价格
     */
    void batchDeletePrices(String[] ids);

    /**
     * 复制价格
     */
    String copyPrice(String id);

    /**
     * 修改价格状态
     */
    void changePriceStatus(String id, Integer status);

    /**
     * 获取价格变更日志
     */
    List<PriceLogDTO> getPriceChangeLog(String priceId);

    /**
     * 获取价格类型字典
     */
    List<DictDTO> getTypeDict();

    /**
     * 获取价格状态字典
     */
    List<DictDTO> getStatusDict();
}

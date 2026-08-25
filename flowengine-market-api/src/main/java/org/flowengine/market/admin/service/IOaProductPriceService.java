package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductPriceBo;
import org.flowengine.market.admin.domain.entity.OaProductPrice;
import org.flowengine.market.admin.domain.vo.OaProductPriceVo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 产品价格方案 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductPriceService {

    /**
     * 分页查询价格方案列表
     */
    IPage<OaProductPrice> queryPageList(OaProductPriceBo bo);

    /**
     * 查询所有价格方案列表
     */
    List<OaProductPrice> queryList(OaProductPriceBo bo);

    /**
     * 获取价格方案详情
     */
    OaProductPrice getById(String id);

    /**
     * 获取价格方案表单数据
     */
    OaProductPriceVo getFormData(String id);

    /**
     * 新增价格方案
     */
    Boolean insert(OaProductPriceBo bo);

    /**
     * 修改价格方案
     */
    Boolean update(OaProductPriceBo bo);

    /**
     * 删除价格方案
     */
    Boolean deleteById(String id);

    /**
     * 复制价格方案
     */
    Boolean copyById(String id);

    /**
     * 修改状态
     */
    Boolean updateStatus(String id, Integer status);

    /**
     * 计算价格
     */
    Map<String, Object> getPriceCount(String priceId, String selectIds, Integer number);

    /**
     * 获取绑定版本列表
     */
    List<OaProductPrice> queryBindingVersionList(String id);
}

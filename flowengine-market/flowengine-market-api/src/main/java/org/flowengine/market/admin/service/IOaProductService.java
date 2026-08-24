package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductBo;
import org.flowengine.market.admin.domain.entity.OaProduct;
import org.flowengine.market.admin.domain.vo.OaProductVo;

import java.util.List;
import java.util.Map;

/**
 * 产品 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductService {

    /**
     * 分页查询产品列表
     */
    IPage<OaProduct> queryPageList(OaProductBo bo);

    /**
     * 查询所有产品列表
     */
    List<OaProduct> queryList(OaProductBo bo);

    /**
     * 获取产品详情
     */
    OaProduct getById(String id);

    /**
     * 获取产品表单数据
     */
    OaProductVo getFormData(String id);

    /**
     * 新增产品
     */
    Boolean insert(OaProductBo bo);

    /**
     * 修改产品
     */
    Boolean update(OaProductBo bo);

    /**
     * 删除产品
     */
    Boolean deleteById(String id);

    /**
     * 复制产品
     */
    Boolean copyById(String id);

    /**
     * 获取产品版本列表
     */
    List<OaProduct> queryVersionList(String id);

    /**
     * 获取产品统计信息
     */
    Map<String, Object> getStatistics();
}

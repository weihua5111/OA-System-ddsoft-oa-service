package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductIntroDiffBo;
import org.flowengine.market.admin.domain.entity.OaProductIntroDiff;

/**
 * 产品自定义配置 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductIntroDiffService {

    /**
     * 分页查询配置列表
     */
    IPage<OaProductIntroDiff> queryPageList(OaProductIntroDiffBo bo);

    /**
     * 获取配置详情
     */
    OaProductIntroDiff getById(String id);

    /**
     * 新增配置
     */
    Boolean insert(OaProductIntroDiffBo bo);

    /**
     * 修改配置
     */
    Boolean update(OaProductIntroDiffBo bo);

    /**
     * 删除配置
     */
    Boolean deleteById(String id);

    /**
     * 根据产品ID查询配置列表
     */
    java.util.List<OaProductIntroDiff> queryByProductId(String productId);
}

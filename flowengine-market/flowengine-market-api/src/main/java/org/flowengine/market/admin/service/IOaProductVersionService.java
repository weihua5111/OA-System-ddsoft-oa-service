package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductVersionBo;
import org.flowengine.market.admin.domain.entity.OaProductVersion;

/**
 * 产品版本 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductVersionService {

    /**
     * 分页查询版本列表
     */
    IPage<OaProductVersion> queryPageList(OaProductVersionBo bo);

    /**
     * 获取版本详情
     */
    OaProductVersion getById(String id);

    /**
     * 新增版本
     */
    Boolean insert(OaProductVersionBo bo);

    /**
     * 修改版本
     */
    Boolean update(OaProductVersionBo bo);

    /**
     * 删除版本
     */
    Boolean deleteById(String id);

    /**
     * 根据产品ID查询版本列表
     */
    java.util.List<OaProductVersion> queryByProductId(String productId);
}

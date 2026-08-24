package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductItemBo;
import org.flowengine.market.admin.domain.entity.OaProductItem;
import org.flowengine.market.admin.domain.vo.OaProductItemVo;

/**
 * 产品项 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductItemService {

    /**
     * 分页查询产品项列表
     */
    IPage<OaProductItem> queryPageList(OaProductItemBo bo);

    /**
     * 查询所有产品项列表
     */
    java.util.List<OaProductItem> queryList(OaProductItemBo bo);

    /**
     * 获取产品项详情
     */
    OaProductItem getById(String id);

    /**
     * 获取产品项表单数据
     */
    OaProductItemVo getFormData(String id);

    /**
     * 新增产品项
     */
    Boolean insert(OaProductItemBo bo);

    /**
     * 修改产品项
     */
    Boolean update(OaProductItemBo bo);

    /**
     * 删除产品项
     */
    Boolean deleteById(String id);

    /**
     * 修改产品项状态
     */
    Boolean updateStatus(String id, Integer status);
}

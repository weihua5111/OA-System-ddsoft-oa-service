package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductCategoryBo;
import org.flowengine.market.admin.domain.entity.OaProductCategory;
import org.flowengine.market.admin.domain.vo.OaProductCategoryVo;

import java.util.List;

/**
 * 产品分类 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductCategoryService {

    /**
     * 分页查询分类列表
     */
    IPage<OaProductCategory> queryPageList(OaProductCategoryBo bo);

    /**
     * 查询所有分类列表
     */
    List<OaProductCategory> queryList(OaProductCategoryBo bo);

    /**
     * 获取分类树形结构
     */
    List<OaProductCategoryVo> queryTreeList();

    /**
     * 获取分类详情
     */
    OaProductCategory getById(String id);

    /**
     * 新增分类
     */
    Boolean insert(OaProductCategoryBo bo);

    /**
     * 修改分类
     */
    Boolean update(OaProductCategoryBo bo);

    /**
     * 删除分类
     */
    Boolean deleteById(String id);

    /**
     * 校验分类名称唯一性
     */
    Boolean checkUnique(OaProductCategoryBo bo);
}

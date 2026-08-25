package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketSpecialBo;
import org.flowengine.market.admin.domain.entity.MarketSpecial;

import java.util.List;

/**
 * 专题 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketSpecialService {

    /**
     * 分页查询专题列表
     */
    IPage<MarketSpecial> queryPageList(MarketSpecialBo bo);

    /**
     * 查询专题列表(不分页)
     */
    List<MarketSpecial> queryList(MarketSpecialBo bo);

    /**
     * 获取专题详情
     */
    MarketSpecial getById(String id);

    /**
     * 新增专题
     */
    Boolean insert(MarketSpecialBo bo);

    /**
     * 修改专题
     */
    Boolean update(MarketSpecialBo bo);

    /**
     * 删除专题
     */
    Boolean deleteById(String id);

    /**
     * 批量删除专题
     */
    Boolean deleteByIds(List<String> ids);

    /**
     * 浏览专题(浏览数+1)
     */
    Boolean view(String id);

    /**
     * 点赞专题(点赞数+1)
     */
    Boolean like(String id);
}

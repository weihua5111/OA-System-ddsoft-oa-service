package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketArticleBo;
import org.flowengine.market.admin.domain.entity.MarketArticle;

/**
 * 营销文章 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketArticleService {

    /**
     * 分页查询文章列表
     */
    IPage<MarketArticle> queryPageList(MarketArticleBo bo);

    /**
     * 获取文章详情
     */
    MarketArticle getById(String id);

    /**
     * 新增文章
     */
    Boolean insert(MarketArticleBo bo);

    /**
     * 修改文章
     */
    Boolean update(MarketArticleBo bo);

    /**
     * 删除文章
     */
    Boolean deleteById(String id);

    /**
     * 点赞
     */
    Boolean like(String id);

    /**
     * 置顶
     */
    Boolean top(String id);

    /**
     * 加精
     */
    Boolean fine(String id);
}

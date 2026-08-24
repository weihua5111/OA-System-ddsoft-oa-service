package org.flowengine.market.domain.repository.market;

import org.flowengine.market.domain.model.aggregate.MarketNotice;

import java.util.List;
import java.util.Optional;

/**
 * 市场公告仓储接口
 * <p>
 * 定义市场公告聚合根的持久化操作接口，位于领域层。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MarketNoticeRepository {

    /**
     * 根据ID查询公告
     *
     * @param id 公告ID
     * @return 市场公告聚合根
     */
    Optional<MarketNotice> findById(String id);

    /**
     * 查询所有已发布公告
     *
     * @return 公告列表
     */
    List<MarketNotice> findAllPublished();

    /**
     * 查询所有公告
     *
     * @return 公告列表
     */
    List<MarketNotice> findAll();

    /**
     * 保存公告
     *
     * @param notice 市场公告聚合根
     * @return 保存后的公告
     */
    MarketNotice save(MarketNotice notice);

    /**
     * 删除公告
     *
     * @param id 公告ID
     */
    void deleteById(String id);

    /**
     * 更新公告状态
     *
     * @param id 公告ID
     * @param status 新状态
     * @return 更新行数
     */
    int updateStatus(String id, String status);

    /**
     * 批量更新公告状态
     *
     * @param ids 公告ID列表
     * @param status 新状态
     * @return 更新行数
     */
    int batchUpdateStatus(List<String> ids, String status);
}

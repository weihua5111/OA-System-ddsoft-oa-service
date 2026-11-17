package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerWinReview;

import java.util.Collection;

/**
 * 赢单/丢单复盘仓储端口（契约 05 卷 §5.2 opportunity 族子资源 / 附录 A.100.9）。
 * 20261116-chenweihua：close 同步生成、review 补录，一个商机一条；归属借父商机推导。
 */
public interface FePartnerWinReviewRepository {

    /** 分页查（默认序，契约未定义复盘列表端点） */
    PageResult<FePartnerWinReview> selectPage(int pageNum, int pageSize);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerWinReview selectById(Long id);

    /** 按商机 id 查复盘（只查未删除），不存在返回 null；补录守卫用 */
    FePartnerWinReview selectByOppId(Long oppId);

    /** 新增，返回主键 */
    Long insert(FePartnerWinReview entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerWinReview entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.domain.query.FePartnerTagQuery;

import java.util.List;

/**
 * 伙伴标签仓储端口（契约 00 卷分层纪律）。
 * 20261115-chenweihua：company 档，无归属收敛方法。
 */
public interface FePartnerTagRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerTag selectById(Long id);

    /** 分页查，可按 Query 过滤 */
    PageResult<FePartnerTag> selectPage(int pageNum, int pageSize, FePartnerTagQuery query);

    /** 新增，返回主键 */
    Long insert(FePartnerTag entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerTag entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /**
     * 统计同名标签数（只算未删除）。写库前查重翻译成中文文案；逻辑删的旧标签不挡同名新标签。
     *
     * @param name      标签名
     * @param excludeId 排除的主键（改自身传自身 id，新建传 null）
     */
    long countByName(String name, Long excludeId);
}
package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.domain.query.FePartnerCategoryQuery;

import java.util.List;

/**
 * 伙伴分类仓储端口（契约 00 卷分层纪律：领域层只认端口，不认 Mapper）。
 * 20261115-chenweihua：company 档，无归属收敛方法。
 */
public interface FePartnerCategoryRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerCategory selectById(Long id);

    /** 分页查，可按 Query 过滤 */
    PageResult<FePartnerCategory> selectPage(int pageNum, int pageSize, FePartnerCategoryQuery query);

    /** 新增，返回主键 */
    Long insert(FePartnerCategory entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerCategory entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /**
     * 统计同类型同编码分类数（只算未删除）。
     * 唯一性写库前查一次，冲突翻译成中文业务文案；逻辑删的旧分类不挡新编码。
     *
     * @param type      分类类型（purchase / channel）
     * @param code      分类编码
     * @param excludeId 排除的主键（改自身传自身 id，新建传 null）
     */
    long countByCode(String type, String code, Long excludeId);
}
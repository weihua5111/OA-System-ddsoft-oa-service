package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.domain.query.TemplateCategoryQuery;

import java.util.List;

/**
 * 模板分类仓储端口（BP-07）。
 *
 * <p>20261102-chenweihua：短信与邮件的分类在同一张表里，
 * 所以这个端口同时服务两个渠道，靠 {@code categoryType} 区分。
 *
 * <p>领域层只认端口，不认持久化实现（规范 R1/R2/R4）；实现零 XML、零裸 SQL。
 */
public interface FeCrmTemplateCategoryRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmTemplateCategory selectById(Long id);

    /** 按分类名称 + 分类类型查（同一渠道内分类名不允许重复），不存在返回 null */
    FeCrmTemplateCategory selectByName(String categoryName, String categoryType);

    /**
     * 分页查，可按查询条件过滤。
     *
     * <p>20261104-chenweihua：契约 §4.9.2 约定了 {@code GET /crm/template-category/page}，
     * 但这个端点此前一直没实现 —— 前端 createCrudApi 展开出来的 page 指向的是一个不存在的路径。
     */
    PageResult<FeCrmTemplateCategory> selectPage(int pageNum, int pageSize, TemplateCategoryQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmTemplateCategory> selectList(TemplateCategoryQuery query);

    /** 按主键批量查（未删除） */
    List<FeCrmTemplateCategory> selectByIds(List<Long> ids);

    /** 新增，返回主键 */
    Long insert(FeCrmTemplateCategory entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmTemplateCategory entity);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}

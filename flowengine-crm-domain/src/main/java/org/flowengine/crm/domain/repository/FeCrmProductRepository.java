package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmProduct;
import org.flowengine.crm.domain.entity.FeCrmProductCategory;
import org.flowengine.crm.domain.query.ProductQuery;

import java.util.List;

/**
 * 产品主数据仓储端口。
 *
 * <p>20261031-chenweihua：领域层只认这个端口，不认持久化实现（规范 R1/R2/R4）。
 * 实现落在基础设施侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 */
public interface FeCrmProductRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmProduct selectById(Long id);

    /** 按产品编号查（只查未删除），不存在返回 null */
    FeCrmProduct selectByProductNo(String productNo);

    /** 分页查，可按查询条件过滤（条件为 null 则不过滤） */
    PageResult<FeCrmProduct> selectPage(int pageNum, int pageSize, ProductQuery query);

    /** 查列表（调用方必须自行限制条数上限） */
    List<FeCrmProduct> selectList(ProductQuery query);

    /** 新增，返回主键 */
    Long insert(FeCrmProduct entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmProduct entity);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);

    /** 查全部分类（未删除，按层级与排序号升序），用于建树 */
    List<FeCrmProductCategory> selectCategories();

    /** 按主键批量查分类（未删除） */
    List<FeCrmProductCategory> selectCategoriesByIds(List<Long> ids);
}

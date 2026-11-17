package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;

import java.util.List;

/**
 * 价盘仓储端口（契约 03 卷 §3.4，company 档）。
 * 20261116-chenweihua：价盘跨分公司统一，无归属列、分页不做 scope 收敛。
 */
public interface FePartnerPriceItemRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPriceItem selectById(Long id);

    /** 分页查（company 档，无归属收敛） */
    PageResult<FePartnerPriceItem> selectPage(int pageNum, int pageSize, FePartnerPriceItemQuery query);

    /** 按 SKU 查唯一行（只查未删除），不存在返回 null；报单 SKU 校验用 */
    FePartnerPriceItem selectBySku(String sku);

    /** 未删除记录中 SKU 计数（唯一性校验） */
    long countBySku(String sku);

    /** 查全部未删除价盘（consistency 一致性结论用） */
    List<FePartnerPriceItem> selectAll();

    /** 新增，返回主键 */
    Long insert(FePartnerPriceItem entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPriceItem entity);
}
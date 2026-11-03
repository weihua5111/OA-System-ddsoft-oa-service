package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 产品查询条件。
 *
 * <p>20261031-chenweihua：原型《选择产品》的检索位是「产品名称 / 编号」，
 * 左侧分类树点一级分类时右侧按该分类下的产品过滤 ——
 * 所以这里既要有关键词（跨名称与编号），也要有分类（可能命中多级：点一级分类要看到它下面全部产品）。
 */
@Data
@Accessors(chain = true)
public class ProductQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键词：产品名称 / 产品编号 */
    private String keyword;

    /** 分类 id（精确匹配该分类） */
    private Long categoryId;

    /** 分类 id 及其所有下级分类（点一级分类时用它） */
    private List<Long> categoryIds;

    /** 状态：active / inactive；为空则不过滤 */
    private String status;
}

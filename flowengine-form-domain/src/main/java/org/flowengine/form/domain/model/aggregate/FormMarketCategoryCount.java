package org.flowengine.form.domain.model.aggregate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260825-陈伟华-市场属性分类统计值对象
 * <p>
 * 用于 /formMarket/categoryCounts 接口返回各市场属性分类下的表单数量，
 * 前端据此在分类按钮上显示角标，如"精品表单(4)"。
 * <p>
 * 放置在 domain 层是因为 infrastructure 和 application 都依赖此模块，
 * 避免跨层引用导致的编译错误。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FormMarketCategoryCount implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分类编码: recommend / boutique / selected / useMost / justIn */
    private String code;

    /** 分类显示名称: 小编推荐 / 精品表单 / 行业精选 / 使用最多 / 最新上架 */
    private String label;

    /** 该分类下的已发布表单数量 */
    private Integer count;
}
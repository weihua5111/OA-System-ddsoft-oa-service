package org.flowengine.answer.application.dto;

import lombok.Data;
import org.flowengine.answer.domain.entity.QaCategory;

/**
 * 分类 VO（管理端列表 / 发布下拉 / 广场筛选，前后端契约）。
 * 20261127-chenweihua：只暴露前端消费的四列，禁止实体直出——
 * tenantId/delFlag/createBy/updateBy 等内部列不进响应。
 */
@Data
public class CategoryVO {

    /** 分类 ID（String 承载） */
    private String id;

    private String name;

    private Integer sort;

    /** '0' 启用 / '1' 停用 */
    private String status;

    public static CategoryVO from(QaCategory c) {
        CategoryVO vo = new CategoryVO();
        vo.setId(String.valueOf(c.getId()));
        vo.setName(c.getName());
        vo.setSort(c.getSort());
        vo.setStatus(c.getStatus());
        return vo;
    }
}
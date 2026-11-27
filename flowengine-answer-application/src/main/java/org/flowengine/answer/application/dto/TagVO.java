package org.flowengine.answer.application.dto;

import lombok.Data;
import org.flowengine.answer.domain.entity.QaTag;

/**
 * 标签 VO（管理端分页 / 热门标签云，前后端契约）。
 * 20261127-chenweihua：只暴露前端消费的三列，禁止实体直出——
 * tenantId/delFlag/createBy/updateBy 等内部列不进响应。
 */
@Data
public class TagVO {

    /** 标签 ID（String 承载） */
    private String id;

    private String name;

    private Integer useCount;

    public static TagVO from(QaTag t) {
        TagVO vo = new TagVO();
        vo.setId(String.valueOf(t.getId()));
        vo.setName(t.getName());
        vo.setUseCount(t.getUseCount());
        return vo;
    }
}
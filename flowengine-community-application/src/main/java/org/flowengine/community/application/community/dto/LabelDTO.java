package org.flowengine.community.application.community.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 标签 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class LabelDTO {

    /**
     * 标签ID
     */
    private Long id;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 标签名称
     */
    private String labelName;

    /**
     * 标签颜色
     */
    private String labelColor;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 关联文章数
     */
    private Integer articleCount;
}

package org.flowengine.community.application.community.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 小组查询 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GroupQueryDTO extends PageDTO {

    /**
     * 关键词
     */
    private String keyword;

    /**
     * 小组类型：1-公开 2-私有 3-邀请制
     */
    private String groupType;

    /**
     * 分类ID
     */
    private Long categoryId;

    /**
     * 状态
     */
    private String status;
}

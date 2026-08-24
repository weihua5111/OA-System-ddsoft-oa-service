package org.flowengine.community.application.community.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小组列表项 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class GroupListItemDTO {

    /**
     * 小组ID
     */
    private Long id;

    /**
     * 小组名称
     */
    private String groupName;

    /**
     * 小组图标
     */
    private String groupIcon;

    /**
     * 小组类型
     */
    private String groupType;

    /**
     * 小组描述（摘要）
     */
    private String description;

    /**
     * 小组公告
     */
    private String announcement;

    /**
     * 小组成员数量
     */
    private Integer memberCount;

    /**
     * 关注数量
     */
    private Integer followCount;

    /**
     * 文章数量
     */
    private Integer articleCount;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 当前用户身份
     */
    private String userIdentity;

    /**
     * 是否已关注
     */
    private String isFollow;
}

package org.flowengine.community.application.community.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 小组详情 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class GroupDetailDTO {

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
     * 小组类型：1-公开 2-私有 3-邀请制
     */
    private String groupType;

    /**
     * 小组分类ID
     */
    private Long categoryId;

    /**
     * 小组分类名称
     */
    private String categoryName;

    /**
     * 小组描述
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
     * 最大成员数量
     */
    private Integer maxMemberCount;

    /**
     * 关注数量
     */
    private Integer followCount;

    /**
     * 文章数量
     */
    private Integer articleCount;

    /**
     * 小组等级
     */
    private String groupLevel;

    /**
     * 创建人ID
     */
    private String createUserId;

    /**
     * 创建人名称
     */
    private String createUserName;

    /**
     * 状态
     */
    private String status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 标签列表
     */
    private List<LabelDTO> labels;

    /**
     * 当前用户身份：1-创建者 2-管理员 3-普通成员 空-非成员
     */
    private String userIdentity;

    /**
     * 当前用户是否关注：0-未关注 1-已关注
     */
    private String isFollow;
}

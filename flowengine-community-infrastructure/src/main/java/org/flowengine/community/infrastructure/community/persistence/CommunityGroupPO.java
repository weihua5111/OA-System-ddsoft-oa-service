package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组信息表
 * <p>
 * 存储小组的基本信息，包括名称、图标、描述等
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group")
public class CommunityGroupPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组名称
     */
    private String groupName;

    /**
     * 小组图标/头像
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
     * 小组公告
     */
    private String announcement;

    /**
     * 小组人数
     */
    private Integer memberCount;

    /**
     * 最大人数限制
     */
    private Integer maxMemberCount;

    /**
     * 关注数
     */
    private Integer followCount;

    /**
     * 文章数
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
     * 状态：0-正常 1-禁用
     */
    private String status;

    /**
     * 置顶排序
     */
    private Integer topSort;

    /**
     * 热度值
     */
    private Integer heatValue;
}

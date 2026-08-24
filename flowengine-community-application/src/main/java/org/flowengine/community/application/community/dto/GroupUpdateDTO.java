package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小组更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class GroupUpdateDTO {

    /**
     * 小组名称
     */
    @Size(max = 50, message = "小组名称不能超过50个字符")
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
     * 小组描述
     */
    private String description;

    /**
     * 小组公告
     */
    @Size(max = 500, message = "小组公告不能超过500个字符")
    private String announcement;

    /**
     * 最大成员数量
     */
    private Integer maxMemberCount;

    /**
     * 状态：0-正常 1-禁用
     */
    private String status;

    /**
     * 标签列表
     */
    private java.util.List<String> labels;
}

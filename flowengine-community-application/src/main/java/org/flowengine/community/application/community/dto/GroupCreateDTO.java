package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 小组创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class GroupCreateDTO {

    /**
     * 小组名称
     */
    @NotBlank(message = "小组名称不能为空")
    @Size(max = 50, message = "小组名称不能超过50个字符")
    private String groupName;

    /**
     * 小组图标/头像
     */
    private String groupIcon;

    /**
     * 小组类型：1-公开 2-私有 3-邀请制
     */
    private String groupType = "1";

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
     * 标签列表
     */
    private List<String> labels;
}

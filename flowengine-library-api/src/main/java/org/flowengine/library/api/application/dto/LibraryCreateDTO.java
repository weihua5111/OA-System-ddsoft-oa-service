package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 知识库创建DTO
 */
@Data
public class LibraryCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 知识库ID（更新时使用） */
    private String id;

    /** 创建者（更新时传入） */
    private String createBy;

    /** 知识库名称 */
    @NotBlank(message = "知识库名称不能为空")
    private String name;

    /** 知识库编码 */
    @NotBlank(message = "知识库编码不能为空")
    private String code;

    /** 分类ID */
    private String categoryId;

    /** 封面图片 */
    private String coverImage;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort = 0;

    /** 状态(0-草稿 1-已发布) */
    @NotNull(message = "状态不能为空")
    private Integer status;

    /** 允许评论(0-否 1-是) */
    private Integer allowComment = 1;

    /** 允许分享(0-否 1-是) */
    private Integer allowShare = 1;

    /** 权限类型(1-公开 2-部门 3-私有) */
    @NotNull(message = "权限类型不能为空")
    private Integer permissionType = 1;

    /** 可见部门ID列表 */
    private List<Long> visibleDepts;

    /** 可见用户ID列表 */
    private List<Long> visibleUsers;

    /** 标签列表 */
    private List<String> tags;

    /** 备注 */
    private String remarks;
}

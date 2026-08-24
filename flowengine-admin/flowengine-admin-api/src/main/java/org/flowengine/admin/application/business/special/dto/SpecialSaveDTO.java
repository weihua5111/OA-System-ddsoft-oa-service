package org.flowengine.admin.application.business.special.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 专题保存 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "专题保存DTO")
public class SpecialSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题ID（编辑时必填）")
    private String id;

    @Schema(description = "专题名称", required = true)
    @NotBlank(message = "专题名称不能为空")
    @Size(max = 100, message = "专题名称不能超过100个字符")
    private String name;

    @Schema(description = "标题")
    @Size(max = 200, message = "标题不能超过200个字符")
    private String title;

    @Schema(description = "副标题")
    @Size(max = 200, message = "副标题不能超过200个字符")
    private String subTitle;

    @Schema(description = "专题简介/摘要")
    @Size(max = 500, message = "简介不能超过500个字符")
    private String synopsis;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "内容（富文本/HTML）")
    private String content;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "状态: 1-启用 0-禁用")
    private String status;

    @Schema(description = "专题标签1")
    private String labelOne;

    @Schema(description = "专题标签2")
    private String labelTwo;

    @Schema(description = "专题标签3")
    private String labelTree;

    @Schema(description = "作者名称")
    private String author;

    @Schema(description = "作者头像")
    private String authorAvatar;

    @Schema(description = "作者签名")
    private String authorSignature;

    @Schema(description = "分类编码: recommend-推荐, latest-最新, hot-热门")
    private String classifyCode;

    @Schema(description = "是否启用权限控制: 1-是 0-否")
    private String enableAuth;

    @Schema(description = "授权用户ID列表")
    private List<Long> authUserIds;

    @Schema(description = "授权部门ID列表")
    private List<Long> authDeptIds;

    @Schema(description = "授权角色ID列表")
    private List<Long> authRoleIds;

    @Schema(description = "资料文件列表")
    private List<DataFileDTO> dataFiles;

    @Schema(description = "专题类型")
    private String specialType;
}

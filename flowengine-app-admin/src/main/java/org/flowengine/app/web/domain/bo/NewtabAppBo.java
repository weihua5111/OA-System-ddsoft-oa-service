package org.flowengine.app.web.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 新标签页应用业务对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "新标签页应用业务对象")
public class NewtabAppBo extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @NotBlank(message = "应用名称不能为空")
    @Size(max = 100, message = "应用名称长度不能超过100个字符")
    @Schema(description = "应用名称")
    private String name;

    @Size(max = 500, message = "应用URL长度不能超过500个字符")
    @Schema(description = "应用URL")
    private String url;

    @Size(max = 500, message = "应用图标长度不能超过500个字符")
    @Schema(description = "应用图标")
    private String icon;

    @Size(max = 20, message = "图标类型长度不能超过20个字符")
    @Schema(description = "图标类型:emoji/favicon/upload")
    private String iconType;

    @Size(max = 50, message = "版本号长度不能超过50个字符")
    @Schema(description = "版本号")
    private String version;

    @Schema(description = "评分")
    private java.math.BigDecimal rating;

    @Size(max = 50, message = "下载量长度不能超过50个字符")
    @Schema(description = "下载量")
    private String downloads;

    @Schema(description = "标签")
    private List<String> tags;

    @Schema(description = "所属专题ID")
    private Long topicId;

    @Schema(description = "所属分类ID")
    private Long categoryId;

    @Schema(description = "应用描述")
    private String description;

    @Schema(description = "应用截图")
    private List<String> screenshots;

    @Schema(description = "可见用户")
    private List<String> effectiveUser;

    @Schema(description = "可见部门")
    @JsonProperty("effectiveDepartment")
    private List<String> effectiveDept;

    @Schema(description = "可见角色")
    private List<String> effectiveRole;

    @Schema(description = "状态:0-停用 1-启用")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
    private Integer pageNum;
    private Integer pageSize;
}

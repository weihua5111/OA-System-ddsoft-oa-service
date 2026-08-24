package org.flowengine.app.web.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 新标签页应用视图对象
 *
 * @author 陈伟华
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "新标签页应用视图对象")
public class NewtabAppVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "应用名称")
    private String name;

    @Schema(description = "应用URL")
    private String url;

    @Schema(description = "应用图标")
    private String icon;

    @Schema(description = "图标类型:emoji/favicon/upload")
    private String iconType;

    @Schema(description = "版本号")
    private String version;

    @Schema(description = "评分")
    private java.math.BigDecimal rating;

    @Schema(description = "下载量")
    private String downloads;

    @Schema(description = "标签")
    private List<String> tags;

    @Schema(description = "所属专题ID")
    private Long topicId;

    @Schema(description = "专题名称")
    private String topicName;

    @Schema(description = "所属分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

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

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    @Schema(description = "创建人ID")
    private Long createUser;

    @Schema(description = "创建人名称")
    private String createUserName;

    @Schema(description = "备注")
    private String remark;
}

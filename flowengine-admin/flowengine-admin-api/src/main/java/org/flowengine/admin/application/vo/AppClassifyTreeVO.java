package org.flowengine.admin.application.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 应用分类树形结构VO
 *
 * @author ChenWeihua
 */
@Data
@Getter
@Setter
@Accessors(chain = true)
@Schema(description = "应用分类树形结构VO")
public class AppClassifyTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "分类名称")
    private String classifyName;

    @Schema(description = "分类编码")
    private String classifyCode;

    @Schema(description = "分类类型")
    private String type;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "主题颜色")
    private String color;

    @Schema(description = "父级ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    @Schema(description = "层级深度")
    private Integer level;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "是否显示")
    private String isShow;

    @Schema(description = "状态：0-正常，1-停用")
    private Integer status;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "子节点")
    private List<AppClassifyTreeVO> children;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "应用数量")
    private Integer appCount;

    @Schema(description = "业务类型")
    private String businessType;

    // 显式 getter/setter 方法（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getClassifyName() { return classifyName; }
    public void setClassifyName(String classifyName) { this.classifyName = classifyName; }

    public String getClassifyCode() { return classifyCode; }
    public void setClassifyCode(String classifyCode) { this.classifyCode = classifyCode; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getIsShow() { return isShow; }
    public void setIsShow(String isShow) { this.isShow = isShow; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }

    public List<AppClassifyTreeVO> getChildren() { return children; }
    public void setChildren(List<AppClassifyTreeVO> children) { this.children = children; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public Integer getAppCount() { return appCount; }
    public void setAppCount(Integer appCount) { this.appCount = appCount; }

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
}

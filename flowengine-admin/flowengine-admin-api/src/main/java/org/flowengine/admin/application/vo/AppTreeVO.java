package org.flowengine.admin.application.vo;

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
 * 应用树形结构VO
 *
 * @author ChenWeihua
 */
@Data
@Getter
@Setter
@Accessors(chain = true)
@Schema(description = "应用树形结构VO")
public class AppTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "类型：classify-分类，app-应用")
    private String type;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "URL")
    private String url;

    @Schema(description = "打开方式")
    private String openType;

    @Schema(description = "子节点")
    private List<AppTreeVO> children;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "安装状态")
    private String installStatus;

    // 显式 getter/setter 方法（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getOpenType() { return openType; }
    public void setOpenType(String openType) { this.openType = openType; }

    public List<AppTreeVO> getChildren() { return children; }
    public void setChildren(List<AppTreeVO> children) { this.children = children; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getInstallStatus() { return installStatus; }
    public void setInstallStatus(String installStatus) { this.installStatus = installStatus; }
}

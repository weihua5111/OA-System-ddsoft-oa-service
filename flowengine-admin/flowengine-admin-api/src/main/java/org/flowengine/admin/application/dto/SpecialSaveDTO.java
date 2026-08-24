package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.flowengine.admin.domain.model.business.special.entity.SpecialPO;

import java.io.Serial;
import java.io.Serializable;

/**
 * 专题保存DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "专题保存DTO")
public class SpecialSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题ID", example = "1")
    private String id;

    @NotBlank(message = "专题名称不能为空")
    @Size(min = 1, max = 100, message = "专题名称长度必须在1-100之间")
    @Schema(description = "专题名称", example = "新员工入职")
    private String name;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "副标题")
    private String subTitle;

    @Schema(description = "图标URL")
    private String iconUrl;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "路由URL")
    private String routeUrl;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "富文本内容(HTML格式)")
    private String content;

    @Schema(description = "排序值")
    private Integer sortOrder;

    @Schema(description = "状态 1-启用 0-禁用")
    private String status;

    @Schema(description = "启用授权控制")
    private String enableAuth;

    @Schema(description = "授权部门ID列表逗号分隔")
    private String authDeptIds;

    @Schema(description = "授权用户ID列表逗号分隔")
    private String authUserIds;

    public SpecialSaveDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSubTitle() { return subTitle; }
    public void setSubTitle(String subTitle) { this.subTitle = subTitle; }

    public String getIconUrl() { return iconUrl; }
    public void setIconUrl(String iconUrl) { this.iconUrl = iconUrl; }

    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }

    public String getRouteUrl() { return routeUrl; }
    public void setRouteUrl(String routeUrl) { this.routeUrl = routeUrl; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getEnableAuth() { return enableAuth; }
    public void setEnableAuth(String enableAuth) { this.enableAuth = enableAuth; }

    public String getAuthDeptIds() { return authDeptIds; }
    public void setAuthDeptIds(String authDeptIds) { this.authDeptIds = authDeptIds; }

    public String getAuthUserIds() { return authUserIds; }
    public void setAuthUserIds(String authUserIds) { this.authUserIds = authUserIds; }

    /**
     * 转换为专题持久化对象
     */
    public SpecialPO toSpecialPO() {
        SpecialPO po = new SpecialPO();
        po.setId(this.id);
        po.setName(this.name);
        po.setTitle(this.title);
        po.setSubTitle(this.subTitle);
        po.setIconUrl(this.iconUrl);
        po.setCoverImage(this.coverImage);
        po.setRouteUrl(this.routeUrl);
        po.setDescription(this.description);
        po.setContent(this.content);
        po.setSortOrder(this.sortOrder != null ? this.sortOrder : 0);
        po.setStatus(this.status != null ? this.status : SpecialPO.STATUS_ENABLED);
        po.setEnableAuth(this.enableAuth);
        po.setAuthDeptIds(this.authDeptIds);
        po.setAuthUserIds(this.authUserIds);
        return po;
    }
}

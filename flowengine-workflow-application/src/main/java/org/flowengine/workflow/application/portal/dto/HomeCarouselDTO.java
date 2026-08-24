package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 首页轮播图数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HomeCarouselDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 轮播图标题
     */
    private String title;

    /**
     * 轮播图片URL
     */
    private String imageUrl;

    /**
     * 跳转链接
     */
    private String linkUrl;

    /**
     * 跳转方式：_self=当前窗口，_blank=新窗口
     */
    private String target;

    /**
     * 排序值（越小越靠前）
     */
    private Integer sortOrder;

    /**
     * 显示状态：0=隐藏，1=显示
     */
    private Integer status;

    /**
     * 备注说明
     */
    private String remark;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /**
     * 创建Builder
     */
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String title;
        private String imageUrl;
        private String linkUrl;
        private String target = "_self";
        private Integer sortOrder = 0;
        private Integer status = 1;
        private String remark;
        private String createBy;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder title(String title) { this.title = title; return this; }
        public Builder imageUrl(String imageUrl) { this.imageUrl = imageUrl; return this; }
        public Builder linkUrl(String linkUrl) { this.linkUrl = linkUrl; return this; }
        public Builder target(String target) { this.target = target; return this; }
        public Builder sortOrder(Integer sortOrder) { this.sortOrder = sortOrder; return this; }
        public Builder status(Integer status) { this.status = status; return this; }
        public Builder remark(String remark) { this.remark = remark; return this; }
        public Builder createBy(String createBy) { this.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { this.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }

        public HomeCarouselDTO build() {
            return new HomeCarouselDTO(id, title, imageUrl, linkUrl, target,
                sortOrder, status, remark, createBy, createTime, updateBy, updateTime);
        }
    }
}

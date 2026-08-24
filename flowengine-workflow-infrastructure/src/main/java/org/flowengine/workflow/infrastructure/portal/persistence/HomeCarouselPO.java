package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 首页轮播图持久化对象
 * 对应表：fe_home_carousel
 */
@Data
@TableName("fe_home_carousel")
public class HomeCarouselPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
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
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 是否删除：0=未删除，1=已删除
     */
    private Integer delFlag;
}

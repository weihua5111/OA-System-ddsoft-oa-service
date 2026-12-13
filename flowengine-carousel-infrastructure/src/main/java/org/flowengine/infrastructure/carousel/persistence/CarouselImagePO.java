package org.flowengine.infrastructure.carousel.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** sys_carousel_image 持久化对象（M4 carousel 批：表映射注解只允许出现在基础设施侧，注解与列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("sys_carousel_image")
public class CarouselImagePO {

    /** 图片ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 轮播图ID */
    private Long carouselId;

    /** 图片URL */
    private String imageUrl;

    /** 图片描述 */
    private String description;

    /** 是否显示描述 */
    private Boolean showDescription;

    /** 跳转链接 */
    private String linkUrl;

    /** 打开方式：current-当前窗口，new-新窗口 */
    private String openMode;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态：0-禁用，1-启用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志（数据库 char(1)：0存在，1删除） */
    @TableLogic(value = "0", delval = "1")
    private String delFlag;

    /** 租户编号 */
    private String tenantCode;
}

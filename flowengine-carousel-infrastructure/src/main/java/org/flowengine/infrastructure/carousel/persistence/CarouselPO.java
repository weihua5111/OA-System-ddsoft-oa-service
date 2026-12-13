package org.flowengine.infrastructure.carousel.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** sys_carousel 持久化对象（M4 carousel 批：表映射注解只允许出现在基础设施侧，注解与列集与纯化前实体逐字一致，含 imageCount 的 exist=false 列排除口径）。 */
@Data
@Accessors(chain = true)
@TableName("sys_carousel")
public class CarouselPO {

    /** 轮播图ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 轮播图名称 */
    private String name;

    /** 样式ID：1-通栏轮播，2-多图网格，3-普通轮播，4-图文网格 */
    private Integer styleId;

    /** 网格列数（样式2和4使用） */
    private Integer gridColumns;

    /** 是否自动播放 */
    private Boolean autoPlay;

    /** 显示时间（毫秒） */
    private Integer displayTime;

    /** 切换速度（秒） */
    private BigDecimal transitionSpeed;

    /** 状态：0-禁用，1-启用 */
    private Integer status;

    /** 排序号 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;

    /** 图片数量（列表查询统计字段，不持久化） */
    @TableField(exist = false)
    private Integer imageCount;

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

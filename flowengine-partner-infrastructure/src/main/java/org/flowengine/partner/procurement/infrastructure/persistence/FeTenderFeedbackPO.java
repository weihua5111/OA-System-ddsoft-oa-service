package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 投诉建议持久化对象（06 卷 §6.8.2；表 fe_tender_feedback）。at 为 timestamp；status 默认 accepted。
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_feedback")
public class FeTenderFeedbackPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花，受理编号） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 类型（complaint/suggestion/report/consult） */
    private String kind;

    /** 标题（trim 4–50 字） */
    private String title;

    /** 内容（trim 10–500 字） */
    private String content;

    /** 联系方式（语义可空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String contact;

    /** 关联项目编号（语义可空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String projectCode;

    /** 受理时间（yyyy-MM-dd HH:mm:ss） */
    private LocalDateTime at;

    /** 处理状态（accepted/processing/replied） */
    private String status;

    /** 回复 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reply;

    /** 备注 */
    private String remark;

    /** 删除标志（0 存在 1 删除） */
    private String delFlag;

    /** 租户编号 */
    private String tenantId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
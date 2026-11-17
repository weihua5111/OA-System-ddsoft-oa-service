package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 门户资讯持久化对象（06 卷 §6.8.1；表 fe_tender_news）。publishAt 为 date。
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_news")
public class FeTenderNewsPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 标题 */
    private String title;

    /** 标签（policy/platform/industry） */
    private String tag;

    /** 发布日期（yyyy-MM-dd） */
    private LocalDate publishAt;

    /** 摘要 */
    private String summary;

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
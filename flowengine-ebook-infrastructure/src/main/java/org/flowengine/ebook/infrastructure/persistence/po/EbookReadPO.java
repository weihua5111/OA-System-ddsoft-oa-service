package org.flowengine.ebook.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 阅读记录持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_ebook_read")
public class EbookReadPO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 电子书ID
     */
    private String bookId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 阅读时间
     */
    private LocalDateTime readTime;

    /**
     * 阅读进度
     */
    private Integer progress;

    /**
     * 阅读时长（秒）
     */
    private Integer duration;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志
     */
    @TableLogic
    private Integer delFlag;
}

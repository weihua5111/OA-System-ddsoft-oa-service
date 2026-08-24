package org.flowengine.ebook.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 电子书文件持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_ebook_file")
public class EbookFilePO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 电子书ID
     */
    private String bookId;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件路径
     */
    private String filePath;

    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * 文件类型
     */
    private String fileType;

    /**
     * 排序号
     */
    private Integer sortOrder;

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

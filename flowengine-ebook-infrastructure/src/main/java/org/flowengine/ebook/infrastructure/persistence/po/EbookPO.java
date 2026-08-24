package org.flowengine.ebook.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 电子书持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_ebook")
public class EbookPO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 书名
     */
    private String title;

    /**
     * 副标题
     */
    private String subTitle;

    /**
     * 封面图路径
     */
    private String coverPath;

    /**
     * 模块ID
     */
    private String moduleId;

    /**
     * 栏目ID
     */
    private String columnId;

    /**
     * 分类ID
     */
    private String categoryId;

    /**
     * 内容简介
     */
    private String description;

    /**
     * 阅读链接
     */
    private String url;

    /**
     * 阅读量
     */
    private Integer readCount;

    /**
     * 是否公开（0-不公开 1-公开）
     */
    private String publicFlag;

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

    /**
     * 备注
     */
    private String remark;
}

package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 在线表单聚合根
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_online_form")
public class OnlineForm implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 表单名称 */
    private String name;

    /** 表单描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 分类ID */
    private String categoryId;

    /** 设计内容（JSON） */
    private String designContent;

    /** Schema内容（JSON） */
    private String schemaContent;

    /** 发布状态: draft-草稿, published-已发布, offline-已下线 */
    private String publishStatus;

    /** 状态: active-正常, deleted-已删除 */
    private String status;

    /** 浏览次数 */
    private Integer viewCount;

    /** 提交次数 */
    private Integer submitCount;

    /** 标签（逗号分隔） */
    private String tags;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 发布时间 */
    private LocalDateTime publishTime;

    @TableLogic
    private Integer delFlag;
}

package org.flowengine.library.infrastructure.persistence.library.po;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库文档持久化对象
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_lib_document")
public class FeLibDocumentPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    private String title;

    private String code;

    private String libraryId;

    private String categoryId;

    private String parentId;

    private Integer docType;

    private String content;

    private String summary;

    private String coverImage;

    private Integer sort;

    private Integer status;

    private Long visitCount;

    private Long likeCount;

    private Long commentCount;

    private Integer version;

    private String source;

    private String author;

    private String keywords;

    private String tags;

    private String attachments;

    private String remarks;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}

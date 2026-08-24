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
 * 知识库持久化对象
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_lib_library")
public class FeLibLibraryPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    private String name;

    private String code;

    private String categoryId;

    private String categoryName;

    private String coverImage;

    private String description;

    private Integer sort;

    private Integer status;

    private Long visitCount;

    private Long favoriteCount;

    private Long documentCount;

    private Integer allowComment;

    private Integer allowShare;

    private Integer permissionType;

    private String visibleDepts;

    private String visibleUsers;

    private String tags;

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

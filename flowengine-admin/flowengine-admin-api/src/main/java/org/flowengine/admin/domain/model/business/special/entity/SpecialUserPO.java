package org.flowengine.admin.domain.model.business.special.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题授权用户实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_special_user")
public class SpecialUserPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题ID */
    private String specialId;

    /** 用户ID */
    private Long userId;

    /** 专题类型: service-服务专题, work-办事专题, app-应用专题 */
    private String specialType;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    private String delFlag;
}

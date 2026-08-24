package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用分类权限值对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_app_classify_permission")
public class AppClassifyPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 分类ID */
    private String classifyId;

    /** 权限类型: 1-用户 2-部门 3-角色 */
    private String permissionType;

    /** 目标ID */
    private String targetId;

    /** 目标名称 */
    private String targetName;

    private LocalDateTime createTime;
}

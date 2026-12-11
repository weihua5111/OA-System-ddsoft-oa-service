package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用分类权限值对象
 *
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_app_classify_permission")
public class AppClassifyPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    // 20261212-chenweihua 权限类型码单一真源：保存与详情分流原先各写一套 "1"/"2"/"3" 字面量，收成常量
    /** 权限类型：用户 */
    public static final String TYPE_USER = "1";
    /** 权限类型：部门 */
    public static final String TYPE_OFFICE = "2";
    /** 权限类型：角色 */
    public static final String TYPE_ROLE = "3";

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

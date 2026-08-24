package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 通讯录整体配置（默认级别 + 三类人员范围）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_address_setting")
public class AddressSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 配置键：dataLevel / deptUser / companyUser / organizationUser */
    private String configKey;

    /** 默认级别：0-默认 1-仅本部门 2-仅本公司 3-全部 */
    private Integer dataLevel;

    /** 人员ID列表，逗号分隔 */
    private String userIds;

    /** 人员名称列表，逗号分隔 */
    private String userNames;

    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String KEY_DATA_LEVEL = "dataLevel";
    public static final String KEY_DEPT_USER = "deptUser";
    public static final String KEY_COMPANY_USER = "companyUser";
    public static final String KEY_ORG_USER = "organizationUser";
}
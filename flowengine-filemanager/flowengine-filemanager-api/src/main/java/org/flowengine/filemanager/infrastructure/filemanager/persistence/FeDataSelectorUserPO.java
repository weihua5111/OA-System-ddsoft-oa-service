package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-数据选择器用户表
 * 对应j系统 hao_file_data_selector_user
 */
@Data
@TableName("fe_data_selector_user")
public class FeDataSelectorUserPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 数据选择器ID
     */
    private Long selectorId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名称
     */
    private String userName;

    /**
     * 部门ID
     */
    private String deptId;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 是否自动分配 0-否 1-是
     */
    private String autoAssign;

    /**
     * 备注
     */
    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;
}

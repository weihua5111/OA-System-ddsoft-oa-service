package org.flowengine.system.domain;

import lombok.Data;
import java.io.Serializable;

/**
 * 部门领域模型（flowengine-domain 桩实现）
 * <p>
 * 用于兼容旧 Controller，真实数据由 ruoyi-system 通过适配器提供。
 *
 * @author 陈伟华
 */
@Data
public class SysDept implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Long parentId;

    private String ancestors;

    private String deptName;

    private Integer orderNum;

    private String leader;

    private String phone;

    private String email;

    private String status;

    private String deptCategory;

    private String delFlag;

    private String createBy;

    private String updateBy;

    private String remark;
}

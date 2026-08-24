package org.flowengine.system.domain.vo;

import lombok.Data;

/**
 * 岗位视图对象
 * 兼容 ruoyi-system 的 SysPostVo
 *
 * @author 陈伟华
 * @note 20260410-新增：岗位VO
 */
@Data
public class SysPostVo {

    private Long postId;

    private String postCode;

    private String postName;

    private Integer postSort;

    private String status;

    private Long deptId;

    private String postCategory;

    private String tenantId;

    private String remark;

    private String createBy;

    private String createTime;

    private String updateBy;

    private String updateTime;
}

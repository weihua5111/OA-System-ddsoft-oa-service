package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serializable;

/**
 * 应用权限表 newtab_app_permission
 * 20260515-陈伟华-控制应用的可见范围
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("newtab_app_permission")
public class NewtabAppPermission extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // 表无 create_dept 列且 create_by 为 varchar，与 BaseEntity 的 Long 审计字段不符
    // （SELECT 会拼出不存在的 create_dept 导致整查询 500），参照 NewtabPageSettings 屏蔽
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /**
     * 应用ID
     */
    private Long appId;

    /**
     * 权限类型:user/dept/role
     */
    private String permissionType;

    /**
     * 权限对象ID
     */
    private Long permissionId;

    /**
     * 来源:pc/mobile/all
     *
     * 20261020-chenweihua-屏蔽该字段的列映射。
     * newtab_app_permission 表**没有 source 列**（baseline schema-baseline-20261018.sql 与
     * 实测 dev 库 information_schema 均无），而实体却声明了它且未标 exist=false，
     * MyBatis-Plus 生成的 SELECT 会带上不存在的列：
     *   SELECT id,app_id,...,source,tenant_id FROM newtab_app_permission
     *   → 错误: 字段 "source" 不存在
     * 直接导致 GET /newtab/app-permission/get 与 /has-permission 必然 500。
     * 与上面 createDept/createBy/updateBy 同一类问题，同一处理方式。
     */
    @TableField(exist = false)
    private String source;

    /**
     * 删除标志:0-正常 1-已删除
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}

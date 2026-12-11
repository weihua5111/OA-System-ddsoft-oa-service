package org.flowengine.configuration.domain.model.configuration.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自定义皮肤配置实体
 * 基础设置「样式相关」菜单的皮肤列表，一张皮肤对应一条记录。
 * 用户/部门使用范围以 JSON 文本存储（useMemberList / departmentList）。
 */
@Data
@Accessors(chain = true)
@TableName("sys_css_setting")
public class CssSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 皮肤ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 皮肤名称 */
    private String name;

    /** 生效用户列表（JSON 数组文本） */
    private String useMemberList;

    /** 生效部门列表（JSON 数组文本） */
    private String departmentList;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private Integer delFlag;

    /** 租户编号 */
    private String tenantCode;

    /** 编辑覆盖：名称与使用范围 JSON 文本（序列化在应用层）并落更新审计 */
    public void applyEdit(String name, String useMemberListJson, String departmentListJson, String userId) {
        this.name = name;
        this.useMemberList = useMemberListJson;
        this.departmentList = departmentListJson;
        this.updateBy = userId;
        this.updateTime = LocalDateTime.now();
    }

    /** 新增时补落创建审计（更新审计已由 applyEdit 落） */
    public void stampCreateAudit(String userId) {
        this.createBy = userId;
        this.createTime = LocalDateTime.now();
    }
}
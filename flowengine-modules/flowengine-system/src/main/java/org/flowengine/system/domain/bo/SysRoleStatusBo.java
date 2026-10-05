package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色启用停用 bo
 *
 * 单独建 bo 而不是复用 {@link SysRoleBo}：本接口只接收 roleId 与 status，
 * 而 SysRoleBo 的 roleName/roleKey/roleSort 是 @NotBlank，@Validated 会把
 * 「只切状态」的请求判为非法。SysRoleBo 的必填项没有分组，无法靠 groups 规避。
 */
@Data
public class SysRoleStatusBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 角色 ID
     */
    @NotNull(message = "角色ID不能为空")
    private Long roleId;

    /**
     * 状态（0正常 1停用）
     *
     * {@code @NotBlank} 不能省：@Pattern 按 Bean Validation 规范对 null 判为合法，
     * 只写 @Pattern 时「不传 status」能通过校验，随后 service 的
     * {@code .set(SysRole::getStatus, null)} 会把状态字段清空 —— 静默改坏数据比报错更糟。
     */
    @NotBlank(message = "角色状态不能为空")
    @Pattern(regexp = "^[01]$", message = "角色状态只能是 0 或 1")
    private String status;
}

package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 演示授权名册（仅演示态使用）：记录演示用户持有的岗位/权限，扫描据此复现冲突。
 * 生产环境由真实身份与授权同步视图替换本数据源。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SodDemoGrant extends AuditEntity {

    private String userId;

    private String userName;

    private String roleCode;

    private String roleName;

    private String privilegeCode;

    private String privilegeName;
}

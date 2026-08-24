package org.flowengine.common.core.domain.dto;

import java.io.Serializable;

/**
 * 数据权限DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class DataPermissionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long userId;
    private Long deptId;
    private String dataScope;

    public DataPermissionDTO() {}

    public DataPermissionDTO(Long userId, Long deptId, String dataScope) {
        this.userId = userId;
        this.deptId = deptId;
        this.dataScope = dataScope;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getDataScope() {
        return dataScope;
    }

    public void setDataScope(String dataScope) {
        this.dataScope = dataScope;
    }
}

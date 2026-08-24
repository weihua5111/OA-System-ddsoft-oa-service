package org.flowengine.infrastructure.facade.system.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 系统部门DTO（防层叠使用）
 * <p>
 * 隔离 dromara.system.domain 对核心业务的影响，
 * 仅暴露FlowEngine 服务所需的最小字段集合
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
@Schema(description = "系统部门")
public class SysDeptDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "父部门ID")
    private Long parentId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "部门分类")
    private String deptCategory;

    @Schema(description = "排序号")
    private Integer orderNum;

    @Schema(description = "负责人")
    private Long leader;

    @Schema(description = "联系电话")
    private String phone;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "祖级列表")
    private String ancestors;

    @Schema(description = "租户ID")
    private Long tenantId;

    /**
     * 子部门列表（非持久化字段）
     */
    @Schema(description = "子部门列表")
    private List<SysDeptDTO> children;

    /**
     * 默认构造函数
     */
    public SysDeptDTO() {}

    /**
     * 全参数构造函数
     */
    public SysDeptDTO(Long deptId, Long parentId, String deptName, String deptCategory,
                      Integer orderNum, Long leader, String phone, String email,
                      Integer status, String ancestors, Long tenantId, List<SysDeptDTO> children) {
        this.deptId = deptId;
        this.parentId = parentId;
        this.deptName = deptName;
        this.deptCategory = deptCategory;
        this.orderNum = orderNum;
        this.leader = leader;
        this.phone = phone;
        this.email = email;
        this.status = status;
        this.ancestors = ancestors;
        this.tenantId = tenantId;
        this.children = children;
    }

    /**
     * 判断部门是否正常状态
     */
    public boolean isNormal() {
        return status != null && status == 0;
    }

    /**
     * 判断是否为根部门
     */
    public boolean isRoot() {
        return parentId != null && parentId == 0L;
    }

    // Getters and Setters
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public String getDeptCategory() { return deptCategory; }
    public void setDeptCategory(String deptCategory) { this.deptCategory = deptCategory; }
    public Integer getOrderNum() { return orderNum; }
    public void setOrderNum(Integer orderNum) { this.orderNum = orderNum; }
    public Long getLeader() { return leader; }
    public void setLeader(Long leader) { this.leader = leader; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getAncestors() { return ancestors; }
    public void setAncestors(String ancestors) { this.ancestors = ancestors; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public List<SysDeptDTO> getChildren() { return children; }
    public void setChildren(List<SysDeptDTO> children) { this.children = children; }

    /**
     * 静态工厂方法
     */
    public static SysDeptDTO of(Long deptId, Long parentId, String deptName) {
        return new SysDeptDTO(deptId, parentId, deptName, null, null, null, null, null, null, null, null, null);
    }
}

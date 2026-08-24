package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 20260328-陈伟华-表单设计分类 PO（持久化对象）
 * 迁移自 jeespring-formdesign/FormDesignGroup.java
 */
@TableName(value = "form_design_group", autoResultMap = true)
public class FormDesignGroupPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 分类ID */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 分类名称 */
    private String name;

    /** 排序号 */
    private Integer sortNo;

    /** 父级ID */
    private String parentId;

    /** 所有父级ID */
    private String parentIds;

    /** 所有父级名称 */
    private String parentNames;

    /** 创建用户ID */
    private String createUserId;

    /** 创建用户名称 */
    private String createUserName;

    /** 创建用户部门 */
    private String createDept;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新用户ID */
    private String updateUserId;

    /** 更新用户名称 */
    private String updateUserName;

    /** 更新用户部门 */
    private String updateDept;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;

    /** 子节点（树组装用，非表字段） */
    @TableField(exist = false, typeHandler = JacksonTypeHandler.class)
    private List<FormDesignGroupPO> children = new ArrayList<>();

    // 显式 getter/setter（解决 Lombok 在 JDK25 下可能的兼容性问题）
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getParentIds() { return parentIds; }
    public void setParentIds(String parentIds) { this.parentIds = parentIds; }
    public String getParentNames() { return parentNames; }
    public void setParentNames(String parentNames) { this.parentNames = parentNames; }
    public String getCreateUserId() { return createUserId; }
    public void setCreateUserId(String createUserId) { this.createUserId = createUserId; }
    public String getCreateUserName() { return createUserName; }
    public void setCreateUserName(String createUserName) { this.createUserName = createUserName; }
    public String getCreateDept() { return createDept; }
    public void setCreateDept(String createDept) { this.createDept = createDept; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateUserId() { return updateUserId; }
    public void setUpdateUserId(String updateUserId) { this.updateUserId = updateUserId; }
    public String getUpdateUserName() { return updateUserName; }
    public void setUpdateUserName(String updateUserName) { this.updateUserName = updateUserName; }
    public String getUpdateDept() { return updateDept; }
    public void setUpdateDept(String updateDept) { this.updateDept = updateDept; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<FormDesignGroupPO> getChildren() { return children; }
    public void setChildren(List<FormDesignGroupPO> children) { this.children = children; }
}
package org.flowengine.domain.model.form.aggregate;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 20260328-陈伟华-表单设计分类聚合根
 * 迁移自 jeespring-formdesign/FormDesignGroup.java
 * 
 * 表单设计分类实体，用于组织和管理表单
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormDesignGroup {

    /** 分类ID */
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
    private Integer delFlag;

    /** 备注 */
    private String remark;

    /** 子分类列表 */
    private List<FormDesignGroup> children;

    /**
     * 20260328-陈伟华-创建新的分类
     */
    public static FormDesignGroup create(String name, Integer sortNo, String parentId) {
        return FormDesignGroup.builder()
                .name(name)
                .sortNo(sortNo)
                .parentId(parentId != null ? parentId : "0")
                .delFlag(0)
                .createTime(LocalDateTime.now())
                .children(new ArrayList<>())
                .build();
    }

    /**
     * 20260328-陈伟华-是否为根节点
     */
    public boolean isRoot() {
        return "0".equals(parentId) || parentId == null;
    }

    /**
     * 20260328-陈伟华-添加子分类
     */
    public void addChild(FormDesignGroup child) {
        if (this.children == null) {
            this.children = new ArrayList<>();
        }
        this.children.add(child);
    }

    /**
     * 20260328-陈伟华-标记删除
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }
}

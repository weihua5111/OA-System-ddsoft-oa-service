package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 表单设计分类聚合根
 *
 * 树形结构分类，用于组织表单（指标分类 / 表单分类）
 *
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormDesignGroup {

    /** 分类ID */
    private String id;

    /** 分类名称 */
    private String name;

    /** 排序号 */
    private Integer sortNo;

    /** 父级ID */
    private String parentId;

    /** 所有父级ID（以逗号分隔） */
    private String parentIds;

    /** 所有父级名称 */
    private String parentNames;

    private String createUserId;
    private String createUserName;
    private String createDept;
    private LocalDateTime createTime;
    private String updateUserId;
    private String updateUserName;
    private String updateDept;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;

    /** 子节点（树组装用） */
    @Builder.Default
    private List<FormDesignGroup> children = new ArrayList<>();

    /**
     * 工厂方法：创建新分类
     */
    public static FormDesignGroup create(String name, Integer sortNo, String parentId) {
        LocalDateTime now = LocalDateTime.now();
        return FormDesignGroup.builder()
                .name(name)
                .sortNo(sortNo)
                .parentId(parentId)
                .createTime(now)
                .updateTime(now)
                .delFlag(0)
                .children(new ArrayList<>())
                .build();
    }

    // 20261212-chenweihua 分类更新补丁与子链推导收进实体：null 覆写是既有补丁语义；子链 null 拼成 "null" 字面量逐字保持
    /**
     * 更新补丁：名称/排序无条件覆写（传 null 即清空），同时记录更新人与更新时间。
     */
    public void applyUpdate(String name, Integer sortNo, String updateUserId, String updateUserName) {
        this.name = name;
        this.sortNo = sortNo;
        this.updateUserId = updateUserId;
        this.updateUserName = updateUserName;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 级联删除子分类用的 parentIds 链：父链 + "-" + 自身 id。
     * parentIds 为 null 时拼出 "null" 字面量（存量语义，匹配不到任何子链，仅删自身）。
     */
    public String childParentChain() {
        return this.parentIds + "-" + this.id;
    }
}
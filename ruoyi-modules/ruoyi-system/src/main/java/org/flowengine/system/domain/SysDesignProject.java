package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 设计项目实体
 * <p>
 * 对应前端 /ai-project 新建项目表单，设计编辑器 /design/editor/:projectId 按此表关联数据。
 * department/users/roles/maintainers 均以 JSON 数组字符串存储，元素形如 {id,name}，便于回显。
 *
 * @author 陈伟华
 */
@Data
@TableName("sys_design_project")
public class SysDesignProject implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 项目名称 */
    private String name;

    /** 项目说明 */
    private String description;

    /** 使用部门（JSON数组） */
    private String department;

    /** 使用人员（JSON数组） */
    private String users;

    /** 使用角色（JSON数组） */
    private String roles;

    /** 维护人员（JSON数组） */
    private String maintainers;

    /**
     * 布局模式：sider=左侧菜单模式 / sider-mix=左侧混合模式 / sider-mix-top=左侧混合顶部优先 /
     * top=顶部菜单模式 / top-mix-sider=顶部混合侧边优先 / top-mix-header=顶部混合头部优先
     */
    private String layoutMode;

    /** 来源模板ID（可空） */
    private String templateId;

    /** 状态：0正常 1禁用 */
    private String status;

    /** 创建人用户ID */
    private Long userId;

    @TableField(fill = FieldFill.INSERT)
    private Long createDept;

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    /** 删除标志：0正常 2删除 */
    private String delFlag;

    private String remark;
}
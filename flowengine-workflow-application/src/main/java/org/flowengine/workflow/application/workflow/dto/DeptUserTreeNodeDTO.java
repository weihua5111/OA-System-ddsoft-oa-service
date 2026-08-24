package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 部门用户树节点DTO
 *
 * 支持两种节点类型:
 * - dept: 部门节点
 * - user: 用户节点
 */
@Data
@Schema(description = "部门用户树节点")
public class DeptUserTreeNodeDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 节点ID (部门ID或用户ID) */
    @Schema(description = "节点ID")
    private String id;

    /** 节点名称 (部门名称或用户昵称) */
    @Schema(description = "节点名称")
    private String name;

    /** 节点类型: dept-部门, user-用户 */
    @Schema(description = "节点类型")
    private String type;

    /** 父节点ID */
    @Schema(description = "父节点ID")
    private String parentId;

    /** 用户名(用户节点) */
    @Schema(description = "用户名")
    private String userName;

    /** 是否有子节点 */
    @Schema(description = "是否有子节点")
    private Boolean hasChildren;

    /** 子节点列表 */
    @Schema(description = "子节点列表")
    private List<DeptUserTreeNodeDTO> children = new ArrayList<>();

    // ========== 兼容旧字段 ==========

    /** 节点类型(兼容): dept-部门, user-用户 */
    @Schema(description = "节点类型(兼容)")
    private String nodeType;

    /** 部门ID(部门节点) */
    @Schema(description = "部门ID(兼容)")
    private String deptId;

    /** 部门名称(部门节点) */
    @Schema(description = "部门名称(兼容)")
    private String deptName;

    /** 用户ID(用户节点) */
    @Schema(description = "用户ID(兼容)")
    private String userId;

    /** 昵称 */
    @Schema(description = "昵称(兼容)")
    private String nickName;

    /** 手机号 */
    @Schema(description = "手机号(兼容)")
    private String phone;

    /** 邮箱 */
    @Schema(description = "邮箱(兼容)")
    private String email;

    /** 父部门ID(兼容) */
    @Schema(description = "父部门ID(兼容)")
    private String pid;
}

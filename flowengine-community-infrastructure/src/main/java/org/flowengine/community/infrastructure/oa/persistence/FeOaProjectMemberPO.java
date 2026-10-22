package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA项目成员PO
 */
@Data
@TableName("fe_oa_project_member")
public class FeOaProjectMemberPO {

    @Serial
    private static final long serialVersionUID = 1L;

    // 20261022-chenweihua：实表主键是 bigint（序列 fe_oa_project_member_seq），不是 UUID 字符串；
    // 改用雪花 ID 与本仓「主键雪花 ID」约定一致，也避免 UUID 串写进 bigint 列直接报错。
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("project_id")
    private String projectId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String userImage;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String userPhoto;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String deptId;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String deptName;

    @com.baomidou.mybatisplus.annotation.TableField("role_type")
    private String role;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String type;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String stageId;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String roleName;

    // 20261022-chenweihua：实表 join_date 是 date 类型，用 LocalDateTime 读会直接报
    // 「Cannot convert the column of type DATE to requested type java.time.LocalDateTime」。
    @com.baomidou.mybatisplus.annotation.TableField("join_date")
    private LocalDate joinTime;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer sort;

    // 20261022-chenweihua：实表没有 is_leave 列，成员状态改由 status 列承载（'0'在职、'1'离职）。
    @com.baomidou.mybatisplus.annotation.TableField("status")
    private String isLeave;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String remark;
}

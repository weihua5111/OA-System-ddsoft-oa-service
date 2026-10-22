package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA项目PO
 */
@Data
@TableName("fe_oa_project")
public class FeOaProjectPO {

    @Serial
    private static final long serialVersionUID = 1L;

    // 20261022-chenweihua：实表主键是 bigint（序列 fe_oa_project_seq），不是 UUID 字符串；
    // 改用雪花 ID 与本仓「主键雪花 ID」约定一致，也避免 UUID 串写进 bigint 列直接报错。
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("project_no")
    private String projectNo;

    // 20261022-chenweihua：实表只有 project_name 一个名称列（旧的 name/title 双列已合并），
    // 名称语义统一由 name 承载。
    @TableField("project_name")
    private String name;

    // 20261022-chenweihua：实表无此列（旧的 title 列已并入 project_name），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String title;

    @com.baomidou.mybatisplus.annotation.TableField("project_type")
    private String type;

    @TableField("status")
    private String status;

    // 20261022-chenweihua：实表 start_date/end_date 是 date 类型，用 LocalDateTime 读会直接报
    // 「Cannot convert the column of type DATE to requested type java.time.LocalDateTime」。
    @com.baomidou.mybatisplus.annotation.TableField("start_date")
    private LocalDate beginDate;

    @TableField("end_date")
    private LocalDate endDate;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String label;

    @com.baomidou.mybatisplus.annotation.TableField("description")
    private String content;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String cover;

    @TableField("progress")
    private Integer progress;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String color;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String emergency;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String stageFlag;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String useStageId;

    @com.baomidou.mybatisplus.annotation.TableField("is_sub_project")
    private String childProjectFlag;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String childTaskFlag;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String commentFlag;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String reportFlag;

    @TableField("lock_flag")
    private String lockFlag;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private BigDecimal totalTime;

    @TableField("parent_id")
    private String parentId;

    // 20261022-chenweihua：实表只有 parent_id 一个父级列（parent_id 与 parent_stage_id 已合并），
    // 若两个字段都映射 parent_id，MP 生成的 SELECT 会重复出现同一列而报错。
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String parentStageId;

    @com.baomidou.mybatisplus.annotation.TableField("manager_id")
    private String leaderId;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String leaderName;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String leaderPhoto;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer memberCount;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer taskCount;

    @TableField("sort")
    private Integer sort;

    @com.baomidou.mybatisplus.annotation.TableField("target_result")
    private String projectTarget;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String okrTarget;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String contentUrl;

    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String appContentUrl;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;
}

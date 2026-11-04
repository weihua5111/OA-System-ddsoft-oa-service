package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同任务实体（前端 {@code TaskItem}）
 *
 * <p>20261104-chenweihua {@link #commentCount} 是 {@code exist = false} 的派生字段：
 * 评论数写进主表列就成了第二个真相，删评论漏一次计数页面就永久偏大；
 * 列表取完后用一条 GROUP BY 现算（见 SysContractSubAppService#listTasks），
 * 一次查询拿全所有任务的条数，不会随任务数增长变成 N+1。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_task")
public class SysContractTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_PROCESSING = "processing";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_CANCELLED = "cancelled";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;
    private String title;
    private String description;

    /** pending/processing/completed/cancelled */
    private String status;

    /** low/medium/high/urgent */
    private String priority;

    private Long assigneeId;

    /** 负责人姓名快照：选人时一并存，列表不必 join 用户表 */
    private String assigneeName;

    private String assigneeAvatar;
    private LocalDate dueDate;
    private LocalDate startDate;

    /** 实际完成日期：status 置 completed 时由后端补写 */
    private LocalDate completedDate;

    /** 进度百分比 0-100 */
    private Integer progress;

    /** 评论数（派生，不入库） */
    @TableField(exist = false)
    private Integer commentCount;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;
}

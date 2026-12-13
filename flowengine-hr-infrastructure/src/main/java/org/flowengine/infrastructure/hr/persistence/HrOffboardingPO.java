package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 离职单持久化对象（表 hr_offboarding）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_offboarding")
public class HrOffboardingPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 员工 sys_user.user_id */
    private Long userId;

    /** 离职类型（中文枚举，前端逐字）：主动辞职 / 协商解除 / 辞退 / 退休 / 合同到期不续 */
    private String type;

    /** 最后工作日 yyyy-MM-dd */
    private LocalDate lastWorkDate;

    /** 离职原因 */
    private String reason;

    /** 交接清单 JSON 文本 [{item, owner, done}]，整块读写 */
    private String handover;

    /** 结算天数 */
    private Integer settlementDays;

    /** 附件 JSON 文本 [{name, url}]，整块读写 */
    private String attachments;

    /** 单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected */
    private String approvalStatus;

    /** 审批流程实例 id（审批预留，对接 Flowable 前恒空） */
    private String processInstanceId;

    /** 审批人 */
    private String approvedBy;

    /** 审批时间 */
    private LocalDateTime approvedTime;

    /** 审批意见 */
    private String approvalComment;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    private String delFlag;

    /** 租户 id */
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}

package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 排班（表 hr_schedule，V20261117_04）。
 * 契约 date 字段映射 work_date 列（date 为 SQL 类型名，COMMENT 注明）；
 * 排班组成员逐日班次，周末无排班行=休。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_schedule")
public class HrSchedule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 排班日期 yyyy-MM-dd（契约 date 字段映射此列，date 为 SQL 类型名） */
    // B4-T4：@JsonProperty("date") 对齐 attendance.ts HrSchedule.date 契约键（保留字改名出参别名）。
    @JsonProperty("date")
    private LocalDate workDate;

    /** 当日班次 hr_shift.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long shiftId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================

    /** 员工必填（归属锚点，创建校验首项——先于日期解析，缺员工时不消费日期入参） */
    public static void requireUser(Long userId) {
        if (userId == null) {
            throw new ServiceException("请选择员工");
        }
    }

    /** 日期与班次必填（日期解析后调用；顺序：日期 → 班次，防悬空引用致时长计算落空） */
    public static void requireDateAndShift(LocalDate workDate, Long shiftId) {
        if (workDate == null) {
            throw new ServiceException("请选择排班日期");
        }
        if (shiftId == null) {
            throw new ServiceException("请选择班次");
        }
    }

    /** 改期：null 拒绝（空串经应用层解析为 null，同必填口径）；班次存在性需仓储，留在应用层 */
    public void changeWorkDate(LocalDate workDate) {
        if (workDate == null) {
            throw new ServiceException("请选择排班日期");
        }
        this.workDate = workDate;
    }

    /** 创建缺省：未删除、乐观锁基数 0、审计四列（操作人/时间由应用层注入，实体不取登录态） */
    public void initForCreate(String operator, LocalDateTime now) {
        this.delFlag = "0";
        this.revision = 0;
        this.createBy = operator;
        this.createTime = now;
        this.updateBy = operator;
        this.updateTime = now;
    }

    /** 冻结 DTO 无 revision 字段：null 回退先读值，显式携带覆盖（乐观锁基数，冲突仍由仓储 WHERE revision 裁定） */
    public void fallbackRevision(Integer revision) {
        this.revision = revision != null ? revision : this.revision;
    }

    /** 编辑审计：操作人/时间由应用层注入 */
    public void markUpdated(String operator, LocalDateTime now) {
        this.updateBy = operator;
        this.updateTime = now;
    }
}

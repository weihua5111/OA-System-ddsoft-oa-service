package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 考勤班次（表 hr_shift，V20261117_04）。
 * 上下班/休息时刻是 'HH:mm' 无秒字符串，varchar(8) 原样存取（不用 time 类型，PG time 出参带秒破坏契约）；
 * late_threshold 是迟到判定边界（TC-ATT-02：30 阈值下 29 不算迟到 / 31 算）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_shift")
public class HrShift implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 班次名称（标准班/早班/晚班等） */
    private String name;

    /** 上班时间 HH:mm（契约 workStart，无秒字符串原样存取） */
    private String workStart;

    /** 下班时间 HH:mm（契约 workEnd） */
    private String workEnd;

    /** 弹性分钟数（标准班 30，早晚班 0） */
    private Integer flexMinutes;

    /** 休息开始 HH:mm（契约 breakStart） */
    private String breakStart;

    /** 休息结束 HH:mm（契约 breakEnd） */
    private String breakEnd;

    /** 迟到判定阈值分钟 */
    private Integer lateThreshold;

    /** 早退判定阈值分钟 */
    private Integer earlyThreshold;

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

    /** HH:mm 无秒时刻（前端 HrShift.workStart 等字段口径，种子 '09:00'） */
    private static final Pattern CLOCK = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    /** 名称是人工识别入口，空白不可用；返回 trim 后名称（创建与编辑共用） */
    public static String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("请填写班次名称");
        }
        return raw.trim();
    }

    /** 上下班时间必填（创建前置，先于格式校验——缺字段与格式错是两种提示） */
    public static void requireWorkWindow(String workStart, String workEnd) {
        if (StringUtils.isBlank(workStart) || StringUtils.isBlank(workEnd)) {
            throw new ServiceException("请填写上下班时间");
        }
    }

    /** HH:mm 校验：非法格式翻译成中文业务异常（文案带原始入参）；返回 trim 后时刻 */
    public static String requireClock(String raw, String label) {
        String v = raw.trim();
        if (!CLOCK.matcher(v).matches()) {
            throw new ServiceException(label + "时间格式非法，应为 HH:mm：" + raw);
        }
        return v;
    }

    /** 可选时刻：空白 → null（无午休），非空必校验 */
    public static String optionalClock(String raw, String label) {
        return StringUtils.isBlank(raw) ? null : requireClock(raw, label);
    }

    /** 分钟数缺省 0（DB DEFAULT 0 口径），负数拒绝 */
    public static Integer nonNegativeMinutes(Integer value, String label) {
        if (value == null) {
            return 0;
        }
        if (value < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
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

    /**
     * 应用编辑入参（先读后改补丁语义）：名称/上下班时刻非空白才覆盖，分钟数非 null 才覆盖，
     * 休息时刻空串清空（无午休）、null 不动；revision null 回退先读值。
     */
    public void applyUpdateFrom(HrShift patch) {
        if (StringUtils.isNotBlank(patch.getName())) {
            this.name = requireName(patch.getName());
        }
        if (StringUtils.isNotBlank(patch.getWorkStart())) {
            this.workStart = requireClock(patch.getWorkStart(), "上班");
        }
        if (StringUtils.isNotBlank(patch.getWorkEnd())) {
            this.workEnd = requireClock(patch.getWorkEnd(), "下班");
        }
        if (patch.getFlexMinutes() != null) {
            this.flexMinutes = nonNegativeMinutes(patch.getFlexMinutes(), "弹性分钟数");
        }
        if (patch.getBreakStart() != null) {
            this.breakStart = optionalClock(patch.getBreakStart(), "休息开始");
        }
        if (patch.getBreakEnd() != null) {
            this.breakEnd = optionalClock(patch.getBreakEnd(), "休息结束");
        }
        if (patch.getLateThreshold() != null) {
            this.lateThreshold = nonNegativeMinutes(patch.getLateThreshold(), "迟到阈值");
        }
        if (patch.getEarlyThreshold() != null) {
            this.earlyThreshold = nonNegativeMinutes(patch.getEarlyThreshold(), "早退阈值");
        }
        if (patch.getRemark() != null) {
            this.remark = patch.getRemark();
        }
        fallbackRevision(patch.getRevision());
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

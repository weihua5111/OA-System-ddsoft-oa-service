package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤组（表 hr_attendance_group，V20261117_04）。
 * member_ids/dept_ids 是 JSON 整块 text 列（String 透传）；
 * shift_id 是默认班次（排班组逐日班次见 hr_schedule）；组-班次关联以 shift_id 索引承接（DTO 无 groupId，不臆造）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_attendance_group")
public class HrAttendanceGroup implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 考勤组名称 */
    private String name;

    /** 考勤制度：fixed 固定班 / scheduled 排班 / free 自由工时 */
    private String kind;

    /** 组内成员 sys_user.user_id 数组 JSON 文本（契约 memberIds），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String memberIds;

    /** 覆盖部门 sys_dept.dept_id 数组 JSON 文本（契约 deptIds），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String deptIds;

    /** 默认班次 hr_shift.id（排班组逐日班次见 hr_schedule） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long shiftId;

    /** 是否允许加班（自由工时组 false） */
    private Boolean overtimeEnabled;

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

    /** 考勤制度三值白名单（与前端 attendance.ts kind union 同口径） */
    private static final List<String> GROUP_KINDS = List.of("fixed", "scheduled", "free");

    /** 名称是人工识别入口，空白不可用；返回 trim 后名称（创建与编辑共用） */
    public static String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("请填写考勤组名称");
        }
        return raw.trim();
    }

    /** 考勤制度缺省 fixed（schema DEFAULT 口径） */
    public static String defaultKind(String raw) {
        return StringUtils.isBlank(raw) ? "fixed" : raw;
    }

    /** 非白名单值拒绝落库（照 B0 validateContractStatus 口径） */
    public static void requireKind(String kind) {
        if (!GROUP_KINDS.contains(kind)) {
            throw new ServiceException("考勤制度非法，应为 fixed/scheduled/free");
        }
    }

    /** JSON 整块字段空白归一 []（照 B0 attachments 口径，防 null/空串落库破坏前端数组解析） */
    public static String normalizeJsonArray(String raw) {
        return StringUtils.isBlank(raw) ? "[]" : raw;
    }

    /**
     * 创建缺省：memberIds/deptIds 空白归一 []、overtimeEnabled false、
     * 未删除、乐观锁基数 0、审计四列（操作人/时间由应用层注入，实体不取登录态）。
     */
    public void initForCreate(String operator, LocalDateTime now) {
        this.memberIds = normalizeJsonArray(this.memberIds);
        this.deptIds = normalizeJsonArray(this.deptIds);
        this.overtimeEnabled = this.overtimeEnabled != null && this.overtimeEnabled;
        this.delFlag = "0";
        this.revision = 0;
        this.createBy = operator;
        this.createTime = now;
        this.updateBy = operator;
        this.updateTime = now;
    }

    /**
     * 应用编辑入参（先读后改补丁语义）：名称/kind 非空白才覆盖（kind 覆盖即重校白名单），
     * JSON 整块字段 null 不动、非 null 覆盖（空串归一 []）；revision null 回退先读值。
     */
    public void applyUpdateFrom(HrAttendanceGroup patch) {
        if (StringUtils.isNotBlank(patch.getName())) {
            this.name = requireName(patch.getName());
        }
        if (StringUtils.isNotBlank(patch.getKind())) {
            requireKind(patch.getKind());
            this.kind = patch.getKind();
        }
        if (patch.getMemberIds() != null) {
            this.memberIds = normalizeJsonArray(patch.getMemberIds());
        }
        if (patch.getDeptIds() != null) {
            this.deptIds = normalizeJsonArray(patch.getDeptIds());
        }
        if (patch.getShiftId() != null) {
            this.shiftId = patch.getShiftId();
        }
        if (patch.getOvertimeEnabled() != null) {
            this.overtimeEnabled = patch.getOvertimeEnabled();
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

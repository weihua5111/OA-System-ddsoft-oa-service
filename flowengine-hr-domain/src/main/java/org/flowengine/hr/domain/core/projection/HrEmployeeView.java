package org.flowengine.hr.domain.core.projection;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工花名册/档案只读投影行（sys_user + sys_user_extension + sys_dept + sys_user_post/sys_post）。
 * 20261117-chenweihua：不建第二份员工表 —— 员工主数据真源是 sys_user，本视图仅 join 投影。
 * 字段名以主数据真源为准（core.ts 注释同口径），前端 id/name/phone 等别名由适配层映射。
 *
 * <p>列别名一律小写下划线（PG 折叠未加引号别名，驼峰别名会让 mapUnderscoreToCamelCase 失配）；
 * 雪花 id 出参序列化为字符串避免前端精度丢失。
 *
 * <p>实表勘察结论（SysUserExtensionMapper.xml 20261022 注释 + 本地库 information_schema）：
 * sys_user_extension 没有 employee_status/entry_date/leave_date/leave_reason 列，
 * 员工在离职状态真源是 sys_user.status；入职/转正日期真源是 sys_user.entry_date/formal_date。
 */
@Data
@Accessors(chain = true)
public class HrEmployeeView implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** sys_user.user_id */
    // 20261117-chenweihua B4-T4：@JsonProperty 对齐 core.ts HrEmployee.id/name/phone 契约键
    // （主数据投影列名 userId/nickName/phonenumber，前端冻结 DTO 消费 id/name/phone；B0「适配层映射」未落地，后端出参别名承接）。
    @JsonProperty("id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 登录账号 */
    private String userName;

    /** 姓名（昵称） */
    @JsonProperty("name")
    private String nickName;

    /** 性别：0 男 / 1 女 / 2 未知 */
    private String sex;

    /** 工号 */
    private String employeeNo;

    /** 主部门 sys_user.dept_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 主部门名称（join sys_dept） */
    private String deptName;

    /** 主岗位：COALESCE(extension.primary_post_id, min(sys_user_post.post_id))，与投影 SQL 同口径 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 主岗位名称（join sys_post） */
    private String postName;

    /** 其余岗位 id（仅 detail 填充；page 行为 null 避免逐行子查询） */
    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> otherPostIds;

    /** 账号状态：0 正常 / 1 停用（员工在离职状态真源） */
    private String status;

    /** 账号是否启用（投影 SQL 直接派生 u.status='0'，前端 HrEmployee.accountActive 同名直出） */
    private Boolean accountActive;

    /** 手机号 */
    @JsonProperty("phone")
    private String phonenumber;

    /** 邮箱 */
    private String email;

    /** 头像 ossId */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long avatar;

    /** 职级（sys_user.user_level，整数档位；与 hr_job_level.id 的映射属后续阶段） */
    private Integer userLevel;

    /** 职级 id（sys_user_extension.job_level_id，hr_job_level.id；前端 HrEmployee.levelId 真源） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long levelId;

    /**
     * 员工状态（派生，前端 HrEmployee.empStatus 口径）：left / retired / probation / regular。
     * 生效离职单存在→left/retired（按离职类型）；否则入职日期+试用月数>今天且无生效转正单→probation；否则 regular。
     */
    private String empStatus;

    /** 试用期月数（最近生效 hr_onboarding.probation_months，按 user_id 关联） */
    private Integer probationMonths;

    /** 银行卡号（sys_user_extension.bank_card；展示侧按权限掩码） */
    private String bankCard;

    /** 离职日期（最近生效 hr_offboarding.last_work_date） */
    private LocalDate leaveDate;

    /** 离职原因（最近生效 hr_offboarding.type，前端 effectOffboarding 以离职类型写 leaveReason 同口径） */
    private String leaveReason;

    /** 学历（hr_education 最高学历 degree 排序优先，回退 sys_user.education） */
    private String education;

    /** 地址（sys_user.address） */
    private String address;

    /** 身份证号：扩展表优先，回退 sys_user.id_card（两处都有列，扩展表是档案维护入口） */
    private String idCard;

    /** 入职日期（extension.hire_date 优先，回退 sys_user.entry_date；前端 HrEmployee.entryDate） */
    private LocalDate entryDate;

    /** 转正日期（最近生效 hr_regularization.regular_date 优先，回退 sys_user.formal_date，再回退入职+试用期满） */
    private LocalDate formalDate;

    /** 备注 */
    private String remark;

    /** 建档时间 */
    private LocalDateTime createTime;

    // ==================== sys_user_extension 扩展字段（LEFT JOIN，可能为空） ====================

    /** 生日（实表列 birth_date） */
    private LocalDate birthday;

    /** 首次参加工作日期（实表列 first_work_date，投影别名 work_start_date，前端 HrEmployee.workStartDate 同名直出） */
    private LocalDate workStartDate;

    /** 籍贯 */
    private String nativePlace;

    /** 民族 */
    private String nation;

    /** 国籍 */
    private String nationality;

    /** 英文名 */
    private String englishName;

    /** 政治面貌 */
    private String political;

    /** 婚姻状况 */
    private String maritalStatus;

    /** 证件类型 */
    private String idType;

    /** 证件有效期（文本，兼容「长期」） */
    private String idExpiry;

    /** 户口性质 */
    private String hukouType;

    /** 户口地址 */
    private String hukouAddress;

    /** 社保号 */
    private String socialSecurityNo;

    /** 公积金号 */
    private String housingFundNo;

    /** 紧急联系人 */
    private String emergencyContact;

    /** 紧急联系电话 */
    private String emergencyPhone;

    /** 现住址（实表列 live_address） */
    private String liveAddress;

    /** 身份证地址（实表列 id_card_address） */
    private String idCardAddress;
}
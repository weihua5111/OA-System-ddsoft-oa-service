package org.flowengine.hr.domain.payroll.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 员工参保登记（表 hr_social_enrollment，V20261117_08）。
 * 方案/基数/起缴月/停缴月；基数=当前定薪基本工资按方案 base_min/base_max 钳位；
 * 基数年度调整批量操作；月份 yyyy-MM varchar(7)；endMonth 空串=在缴，原样存取不转 null。
 *
 * <p>纯 POJO（M4 H2：表映射注解剥离至 infrastructure 侧 HrSocialEnrollmentPO，字段与 Jackson 契约键逐字不变）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
public class HrSocialEnrollment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 社保方案 hr_social_scheme.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long schemeId;

    /** 参保基数（元；=当前定薪基本工资按方案 base_min/base_max 钳位） */
    private BigDecimal base;

    /** 起缴月 yyyy-MM（契约 startMonth，入职月起缴） */
    private String startMonth;

    /** 停缴月 yyyy-MM（契约 endMonth；空串=在缴，原样存取不转 null） */
    private String endMonth;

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
}

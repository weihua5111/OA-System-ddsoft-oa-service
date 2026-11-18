package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 教育经历新增/修改入参（前端 HrEducation，core.ts）。
 * 20261117-chenweihua：userId 创建后不可迁移；日期 yyyy-MM-dd 字符串透传；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrEducationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 学校（必填） */
    private String school;

    /** 专业 */
    private String major;

    /** 学历/学位 */
    private String degree;

    /** 入学日期 yyyy-MM-dd */
    private String startDate;

    /** 毕业日期 yyyy-MM-dd */
    private String endDate;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
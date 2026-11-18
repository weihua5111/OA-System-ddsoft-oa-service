package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 职级新增/修改入参（前端 HrJobLevel，core.ts）。
 * 20261117-chenweihua：code/name 必填；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）（乐观锁）；
 * 审计列/逻辑删除位/租户列不接受客户端入参。
 */
@Data
public class HrJobLevelCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 职级编码（必填，未删除内唯一） */
    private String code;

    /** 职级名称（必填） */
    private String name;

    /** 序列：管理 / 专业 / 技术 / 操作 */
    private String sequence;

    /** 薪资带宽下限（元/月） */
    private BigDecimal salaryMin;

    /** 薪资带宽上限（元/月） */
    private BigDecimal salaryMax;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
package org.flowengine.hr.application.payroll.cmd;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 定薪档案新增/调薪入参（前端 HrSalaryProfile + HrSalaryProfileVersion 成对草稿，
 * types/api/hr/payroll.ts L24-37；salary-profile.vue saveProfile 版本+档案成对写入）。
 * 20261117-chenweihua：create=手动定薪（userId/structureId 必填，一人一档查重），
 * update=调薪（userId/structureId 固定不可改，effectDate/sourceDoc/items 生新版本，旧版本不删）；
 * currentVersionId 由服务按生效日推导（resolveCurrentVersionId 口径：≤今天最新，全未来回落），不由入参指定。
 * 留痕裁决（B1 红线）：本服务纯 CRUD+版本链，不副作用写 changeLog——定薪/调薪留痕由前端成对写或 T5 专用端点原子写
 * （薪资金段掩码照 HrMasks.salary='****'）。revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrSalaryProfileCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（调薪必带；定薪不传） */
    private Long id;

    /** 员工 sys_user.user_id（定薪必填，仅在职；创建后不可迁移） */
    private Long userId;

    /** 薪资结构 hr_salary_structure.id（定薪必填；创建后不可迁移，调薪结构固定） */
    private Long structureId;

    /** 新版本生效日期 yyyy-MM-dd（契约 effectDate，定薪/调薪必填） */
    private String effectDate;

    /** 来源单据标识（契约 sourceDoc，如：入职定薪 / 年度调薪 / 调薪单据 id；必填） */
    private String sourceDoc;

    /** 各项金额快照（契约 items [{itemId, amount}]；逐项非负，itemId 须属该结构） */
    private List<ItemAmount> items;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;

    /**
     * 定薪版本金额行（契约 HrSalaryProfileVersion.items 元素）。
     * itemId 雪花 Long + ToStringSerializer：落库 JSON 文本中 id 为字符串（契约 itemId:string，防前端精度丢失）。
     */
    @Data
    public static class ItemAmount implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 薪资项 hr_salary_item.id */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long itemId;

        /** 金额（元；非负，round2 到分） */
        private BigDecimal amount;
    }
}

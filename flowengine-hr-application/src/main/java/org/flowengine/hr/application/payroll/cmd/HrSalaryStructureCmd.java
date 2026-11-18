package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 薪资结构新增/修改入参（前端 HrSalaryStructure，types/api/hr/payroll.ts L17-22）。
 * 20261117-chenweihua：itemIds 为薪资项 id 数组 JSON 整块文本（契约投影，行项目真源为
 * hr_salary_item.structure_id，照 T2 口径 String 整块读写）；结构+薪资项成对写入由前端编排
 * （salary-structure.vue 后台态逐笔 backendWrite），本服务纯 CRUD 不副作用写 changeLog（B1 裁决红线）。
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrSalaryStructureCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 结构名称（创建必填） */
    private String name;

    /** 适用范围描述（契约 scope，创建必填） */
    private String scope;

    /** 薪资项 id 数组 JSON 文本（契约 itemIds；缺省 '[]'，须为合法 JSON 数组） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String itemIds;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

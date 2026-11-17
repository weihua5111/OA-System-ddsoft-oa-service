package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 核算单新建入参（前端 payroll-effects.ts createRun L266 签名：month/scopeDeptIds/draftId）。
 * 20261117-chenweihua：draftId 由页面打开弹窗一次生成传入，失败重试复用同 id（T4 I1 防后端幻影记录）——
 * 服务端按 draftId 幂等短路；同月同 scope（去重+排序集合等价，TC-PAY-09）唯一有效核算单由服务层校验
 * （scope 为 JSON 列不建唯一索引）。scopeDeptIds 契约字符串雪花数组，Jackson 数字字符串→Long 自动收敛。
 */
@Data
public class HrPayrollRunCreateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 草稿 id（可选；失败重试复用同 id 幂等，不传由服务端雪花生成） */
    private Long draftId;

    /** 核算月份 yyyy-MM（必填，正则+历法双门） */
    private String month;

    /** 核算范围部门 id 数组（必填非空，须全部为有效部门；重复 id 去重后判定 scope 等价） */
    private List<Long> scopeDeptIds;

    /** 备注 */
    private String remark;
}
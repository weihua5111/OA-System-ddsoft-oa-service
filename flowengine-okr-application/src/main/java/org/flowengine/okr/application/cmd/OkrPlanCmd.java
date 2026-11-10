package org.flowengine.okr.application.cmd;

import jakarta.validation.constraints.Size;
import lombok.Data;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;

import java.time.LocalDate;
import java.util.List;

/**
 * OKR 计划命令。
 * 开发时间：2026-11-10 作者：chenweihua
 *
 * <p>{@code /okr/plan} 单建计划时 krId 必填；走 {@code /okr/keyResult/createWithPlan}
 * 时 krId 由刚落库的 KR 决定（此处置空即可），{@code tasks} 是该计划的支撑任务，
 * 至少一条——这是产品硬规则「每个计划要有具体的支撑任务」。
 */
@Data
public class OkrPlanCmd {

    /**
     * 计划主键，仅 {@code POST /okr/plan/update} 读取；新建时留空。
     * 开发时间：2026-11-10 作者：chenweihua —— 与 KeyResultCmd 的 id 同形，
     * 前端编辑弹窗可以把回显的字段原样提交，不必把 id 拼进 URL。
     */
    private Long id;

    /** 所属关键结果；单建计划必填，随 KR 一起创建时忽略 */
    private Long krId;

    /** 计划名称，最长 200（与 fe_okr_plan.title 列宽一致） */
    @Size(max = 200)
    private String title;

    /** 计划说明 */
    @Size(max = 1000)
    private String description;

    /**
     * 附件 JSON 数组：{@code [{"ossId":"..","name":"文件名","url":"访问路径"}]}。
     *
     * <p>20261110-chenweihua：四级附件。编辑时**传空串 "[]" 是清空**、**不传（null）是不改**，
     * 与目标层既有口径一致——附件区没动过就不必回传，避免把并发编辑的附件覆盖掉。
     */
    @Size(max = 8000, message = "附件列表过长")
    private String attachJson;

    private LocalDate startDate;

    private LocalDate endDate;

    /** 计划负责人；为空时服务层取所属 KR 的负责人（与 decompose 的缺省口径一致） */
    private Long ownerId;

    /** 归属部门；为空时取所属 KR 的部门 */
    private Long deptId;

    private Integer sortOrder;

    /** 计划的支撑任务，仅 createWithPlan 链路使用 */
    private List<OkrTaskCreateCmd> tasks;
}

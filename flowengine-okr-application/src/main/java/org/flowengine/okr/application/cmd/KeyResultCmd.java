package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 关键结果创建/更新入参。
 * 20261010-chenweihua：刻意不含 currentValue / progress —— 它们只能由打卡链路写入，
 * 让入参对象里根本不存在这两个字段，比在服务层写 if 拒绝更可靠。
 */
@Data
public class KeyResultCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long objectiveId;

    private String title;

    private String description;

    /**
     * 附件 JSON 数组：{@code [{"ossId":"..","name":"文件名","url":"访问路径"}]}。
     *
     * <p>20261110-chenweihua：四级附件。编辑时**传空串 "[]" 是清空**、**不传（null）是不改**，
     * 与 {@code ObjectiveCmd.attachJson} 同一口径。
     */
    private String attachJson;

    /** numeric / percent / milestone / boolean */
    private String metricType;

    /** committed / aspirational */
    private String krType;

    /** increase / decrease / maintain */
    private String direction;

    private String unit;

    private BigDecimal startValue;

    private BigDecimal targetValue;

    private Long ownerId;

    private Long deptId;

    private BigDecimal weight;

    private Integer sortOrder;

    /**
     * 计划层（仅 /okr/keyResult/createWithPlan 生效）。
     * 开发时间：2026-11-10 作者：chenweihua —— 产品规则「新建 KR 时必须一起建计划、
     * 每条计划至少一条支撑任务」。老接口 /create 不读这个字段，行为保持完全不变。
     */
    private List<OkrPlanCmd> plans;
}

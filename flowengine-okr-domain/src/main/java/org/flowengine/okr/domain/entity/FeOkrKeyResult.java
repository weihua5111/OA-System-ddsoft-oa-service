package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OKR 关键结果 KR。
 * 20261010-chenweihua：三值（start/target/current）是评分引擎的唯一输入。
 *
 * <p>🔴 <b>current_value 只由 CheckIn 打卡写入</b>。任务进度、项目进度一律不落此列——
 * 这是方案 §2 核心红线「任务完成 ≠ KR 达成」的落地。任务全完成只提示「请更新指标值」，
 * 绝不自动改分，否则会出现「任务做完了指标自动变绿」的假达成。
 */
@Data
@Accessors(chain = true)
public class FeOkrKeyResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long objectiveId;

    private Long cycleId;

    private String krNo;

    private String title;

    private String description;

    /**
     * 附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]，列名 attach_json。
     * 20261110-chenweihua：四级（目标/KR/计划/任务）都要能挂附件并在线预览，
     * 与 {@code fe_okr_objective.attach_json} 同构 —— 单列存 JSON、不建附件表。
     */
    private String attachJson;

    /** numeric / percent / milestone / boolean */
    private String metricType;

    /** committed / aspirational */
    private String krType;

    /** increase / decrease / maintain */
    private String direction;

    private String unit;

    /** 基线值，评分分母来源，方案 §4 M4 要求必填 */
    private BigDecimal startValue;

    private BigDecimal targetValue;

    /** 当前值，仅打卡写入 */
    private BigDecimal currentValue;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    private BigDecimal weight;

    /** on_track / at_risk / off_track */
    private String confidence;

    private Integer progress;

    /** 0-1 得分，评分引擎产出 */
    private BigDecimal score;

    private String status;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

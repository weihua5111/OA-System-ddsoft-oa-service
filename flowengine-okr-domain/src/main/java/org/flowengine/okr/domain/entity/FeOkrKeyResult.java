package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.enums.KrTypeEnum;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.domain.service.ScoringEngine;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OKR 关键结果 KR。
 * 三值（start/target/current）是评分引擎的唯一输入。
 *
 * <p><b>current_value 只由 CheckIn 打卡写入</b>。任务进度、项目进度一律不落此列——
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
     * 四级（目标/KR/计划/任务）都要能挂附件并在线预览，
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

    // ==================== 领域规则 ====================
    // 这些不变量原先写在 KeyResultApplicationService（部分与 CheckinApplicationService 各写一遍），
    // 实体只是数据袋。规则跟着数据走：任何入口改这个实体都过同一套校验。

    /**
     * 身份完整性：标题与负责人缺一不可。创建与更新共用，避免两处各写一遍导致口径漂移。
     */
    public void requireIdentity() {
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("关键结果标题不能为空");
        }
        if (ownerId == null) {
            throw new ServiceException("关键结果负责人不能为空");
        }
    }

    /**
     * 指标类型与三值的联合校验。
     * 数值型必须有基线+目标且二者不等（否则分母为 0 永不评分），
     * 且方向与数值大小必须自洽（decrease 型不能 target > start，那是方向填反的信号）。
     * 里程碑/布尔型跳过数值校验——它们本来就没有数值。
     */
    public void validateMetricAndValues() {
        KrMetricTypeEnum type = KrMetricTypeEnum.ofCode(metricType);
        if (StringUtils.isNotBlank(metricType)) {
            boolean known = false;
            for (KrMetricTypeEnum item : KrMetricTypeEnum.values()) {
                if (item.getCode().equals(metricType)) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                throw new ServiceException("非法指标类型：" + metricType);
            }
        }
        if (type == KrMetricTypeEnum.MILESTONE || type == KrMetricTypeEnum.BOOLEAN) {
            return;
        }
        if (startValue == null) {
            throw new ServiceException("关键结果必须填写基线值");
        }
        if (targetValue == null) {
            throw new ServiceException("关键结果必须填写目标值");
        }
        if (startValue.compareTo(targetValue) == 0) {
            throw new ServiceException("基线值与目标值不能相同，否则无法计算评分");
        }
        KrDirectionEnum dir = KrDirectionEnum.ofCode(direction);
        if (dir == KrDirectionEnum.DECREASE && targetValue.compareTo(startValue) > 0) {
            // 降本类 KR：目标值应当小于基线。反了说明方向字段与实际数据打架
            throw new ServiceException("逆向指标的目标值应小于基线值，请检查方向或数值");
        }
        if (dir == KrDirectionEnum.INCREASE && targetValue.compareTo(startValue) < 0) {
            throw new ServiceException("正向指标的目标值应大于基线值，请检查方向或数值");
        }
    }

    /**
     * 从所属目标继承归属：周期一律随目标（避免 KR 与 O 分属不同周期造成统计口径分裂），
     * 部门只在调用方未显式指定时回退到目标部门。
     */
    public void inheritFrom(FeOkrObjective objective) {
        this.cycleId = objective.getCycleId();
        this.deptId = deptId == null ? objective.getDeptId() : deptId;
    }

    /**
     * 创建时的缺省值：承诺型、正向、进行中、未删除。只补空值，不覆盖显式传入的。
     * 进度由三值推算，<b>忽略调用方传入值</b>——外部赋值会让「任务完成 ≠ KR 达成」红线失守。
     */
    public void initForCreate() {
        if (StringUtils.isBlank(krType)) {
            this.krType = KrTypeEnum.COMMITTED.getCode();
        }
        if (StringUtils.isBlank(direction)) {
            this.direction = KrDirectionEnum.INCREASE.getCode();
        }
        if (StringUtils.isBlank(status)) {
            this.status = "active";
        }
        this.delFlag = "0";
        recomputeProgress();
    }

    /** 按三值推算进度（永不用外部传入的 progress）。 */
    public void recomputeProgress() {
        this.progress = ProgressCalculator.calcPercent(startValue, targetValue, currentValue,
                KrDirectionEnum.ofCode(direction));
    }

    /**
     * 应用编辑入参：只覆盖允许经编辑接口修改的字段，并重算进度。
     *
     * <p>附件单独判 null：前端只在附件区变动时回传 attachJson，不传即不改（与目标层同一口径），
     * 免得「改个标题」把别人刚上传的附件清掉。
     * <p><b>currentValue 与 score 不在此列</b>——它们只能由打卡链路经 {@link #applyReading} 写入，
     * 否则「进度 = 打卡产出」这条链路会被绕过。基线/目标变了进度随之重算，但 currentValue 不动。
     */
    public void applyUpdateFrom(FeOkrKeyResult patch) {
        this.title = patch.getTitle();
        this.description = patch.getDescription();
        if (patch.getAttachJson() != null) {
            this.attachJson = patch.getAttachJson();
        }
        this.metricType = patch.getMetricType();
        this.krType = patch.getKrType();
        this.direction = patch.getDirection();
        this.unit = patch.getUnit();
        this.startValue = patch.getStartValue();
        this.targetValue = patch.getTargetValue();
        this.ownerId = patch.getOwnerId();
        this.weight = patch.getWeight();
        this.sortOrder = patch.getSortOrder();
        recomputeProgress();
    }

    /**
     * 数值型 KR 的打卡必须有本次指标值。
     * 里程碑/布尔型跳过——它们的「达成」是打勾而非数值，
     * 强行要求数值会逼用户填 0 或 1，反而污染进度推算。
     *
     * @param reading 本次打卡的指标值
     */
    public void requireMetricValue(BigDecimal reading) {
        KrMetricTypeEnum type = KrMetricTypeEnum.ofCode(metricType);
        if (type == KrMetricTypeEnum.MILESTONE || type == KrMetricTypeEnum.BOOLEAN) {
            return;
        }
        if (reading == null) {
            throw new ServiceException("数值型关键结果必须填写本次指标值");
        }
    }

    /**
     * 落一次指标读数：当前值、进度、建议分<b>三个字段必须一起写</b>。
     *
     * <p>只写 currentValue 不写 progress，列表页与详情页会显示不同的达成度；
     * 不写 score，评分会停留在上一次打卡的旧值。原先 KeyResultApplicationService.calcAndFillProgress
     * 与 CheckinApplicationService.backfillKeyResult 各写一遍同样的三行，收进实体后只有一个写入口。
     */
    public void applyReading(BigDecimal currentValue) {
        this.currentValue = currentValue;
        KrDirectionEnum dir = KrDirectionEnum.ofCode(direction);
        this.progress = ProgressCalculator.calcPercent(startValue, targetValue, currentValue, dir);
        this.score = ScoringEngine.calcScore(startValue, targetValue, currentValue, dir);
    }
}

package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.okr.domain.enums.BlockerStatusEnum;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * 阻塞项。
 * 事件性负面信号，与打卡（周期性正面汇报）生命周期完全不同——
 * 阻塞可跨周存在，打卡每周重置，两者不能合并到一张表。
 *
 * <p>escalated 标记是否已升级：升级后进入上级的风险看板（方案 §4 M5）。
 * 单独成列而非靠 escalate_to 是否为空推断——升级后可能被撤回，撤回时清空 escalate_to
 * 会让「曾经升级过」这段历史消失，而这段历史正是复盘时要看的。
 */
@Data
@Accessors(chain = true)
public class FeOkrBlocker implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long keyResultId;

    private Long objectiveId;

    private Long cycleId;

    private String title;

    private String description;

    private String blockerType;

    /** low / medium / high / critical */
    private String severity;

    /** open / resolving / resolved / closed */
    private String status;

    /** 1 已升级 */
    private String escalated;

    private Long escalateTo;

    private LocalDateTime escalateTime;

    private String resolveDesc;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    private LocalDate dueDate;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================
    // 这些不变量原先写在 BlockerApplicationService 里，实体只是数据袋。
    // 规则跟着数据走：任何入口改这个实体都过同一套校验。

    /** 合法严重程度白名单。不用 enum 是为了让前端能自由扩展文案 */
    private static final Set<String> SEVERITIES = Set.of("low", "medium", "high", "critical");

    /** 身份完整性：必须挂 KR、标题非空。登记前置。 */
    public void requireIdentity() {
        if (keyResultId == null) {
            throw new ServiceException("阻塞项必须关联关键结果");
        }
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("阻塞项标题不能为空");
        }
    }

    /** 严重程度白名单校验；空值放行（登记时缺省 medium）。 */
    public void validateSeverity() {
        if (StringUtils.isBlank(severity)) {
            return;
        }
        if (!SEVERITIES.contains(severity)) {
            throw new ServiceException("非法严重程度：" + severity);
        }
    }

    /**
     * 归属继承自 KR，不接受调用方传入——允许传入就等于允许把阻塞挂到别的目标下，
     * 风险看板会漏掉它真实的归属。负责人/部门只在未指定时回退。
     */
    public void inheritFrom(FeOkrKeyResult kr) {
        this.objectiveId = kr.getObjectiveId();
        this.cycleId = kr.getCycleId();
        this.ownerId = ownerId == null ? kr.getOwnerId() : ownerId;
        this.deptId = deptId == null ? kr.getDeptId() : deptId;
    }

    /**
     * 登记缺省值：未解决、未升级、中等严重度、未删除。只补空不覆盖显式值。
     * escalated 初始必为 '0'：靠 null 判断「是否升级过」会让历史查询三态化。
     */
    public void initForRaise() {
        if (StringUtils.isBlank(status)) {
            this.status = BlockerStatusEnum.OPEN.getCode();
        }
        if (StringUtils.isBlank(escalated)) {
            this.escalated = "0";
        }
        if (StringUtils.isBlank(severity)) {
            this.severity = "medium";
        }
        this.delFlag = "0";
    }

    /**
     * 升级到上级：已解决/已关闭的阻塞不允许升级——把已经了结的问题推给上级
     * 只会制造无效告警。三个字段一起写，返回升级前的对象供留痕。
     *
     * @param escalateTo 升级对象，调用方已保证非空
     * @return 升级前的 escalateTo
     */
    public Long applyEscalation(Long escalateTo) {
        BlockerStatusEnum st = BlockerStatusEnum.ofCode(status);
        if (st == BlockerStatusEnum.RESOLVED) {
            throw new ServiceException("阻塞项已解决，不能升级");
        }
        if (st == BlockerStatusEnum.CLOSED) {
            throw new ServiceException("阻塞项已关闭，不能升级");
        }
        Long before = this.escalateTo;
        this.escalated = "1";
        this.escalateTo = escalateTo;
        this.escalateTime = LocalDateTime.now();
        return before;
    }

    /**
     * 撤回升级：只清 escalateTo 与 escalateTime，<b>escalated 保持 '1'</b>——
     * 「曾经升级过」是事实，撤回的是升级动作而非历史。返回撤回前的对象供留痕。
     */
    public Long withdrawEscalation() {
        Long before = this.escalateTo;
        this.escalateTo = null;
        this.escalateTime = null;
        return before;
    }

    /**
     * 解决阻塞项：说明必填（无说明的「已解决」在复盘阶段毫无价值），
     * 已关闭的不能再解决。状态与说明一起落，返回旧状态供留痕。
     */
    public String resolveWith(String resolveDesc) {
        if (StringUtils.isBlank(resolveDesc)) {
            throw new ServiceException("解决阻塞项必须填写解决说明");
        }
        if (BlockerStatusEnum.CLOSED.getCode().equals(status)) {
            throw new ServiceException("阻塞项已关闭，不能再解决");
        }
        String before = this.status;
        this.status = BlockerStatusEnum.RESOLVED.getCode();
        this.resolveDesc = resolveDesc;
        return before;
    }

    /**
     * 标记处理中：只有 open 可以转 resolving。
     * <b>用字符串相等而非 ofCode</b>——ofCode 对未知码兜底 OPEN，
     * 会把脏状态误判为「未解决」而放行，与原服务口径不一致。
     */
    public String markResolving() {
        if (!BlockerStatusEnum.OPEN.getCode().equals(status)) {
            throw new ServiceException("只有未解决的阻塞项可以标记为处理中");
        }
        String before = this.status;
        this.status = BlockerStatusEnum.RESOLVING.getCode();
        return before;
    }

    /**
     * 关闭（承认不解决了）：原因必填——「不解决」在复盘里是需要解释的决定，
     * 不能是一条无声的状态变更。原因落 resolveDesc，返回旧状态供留痕。
     */
    public String closeWith(String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("关闭阻塞项必须填写原因");
        }
        String before = this.status;
        this.status = BlockerStatusEnum.CLOSED.getCode();
        this.resolveDesc = reason;
        return before;
    }
}

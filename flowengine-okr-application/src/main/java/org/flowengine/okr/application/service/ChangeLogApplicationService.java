package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;
import org.flowengine.okr.application.support.OkrAuditJson;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 变更留痕应用服务（方案 §4 M7，5 项：自动留痕、原因必填、before/after 快照、
 * 变更历史、周期内全量审计）。
 *
 * <p>20261010-chenweihua：本服务是 OKR 的「黑匣子」。目标与 KR 一经确立就不该被静默改动，
 * 而现实中一定会改（业务变了、人走了、指标定错了）。留痕的意义不是阻止改动，
 * 而是让每一次改动都留下「谁、何时、从什么改成什么、为什么」这四个问题的答案。
 *
 * <p><b>为什么方法名是 record 而不是 log</b>：{@code log} 是 slf4j 的既有方法名，
 * 同名会让调用方（以及阅读者）误以为是打日志。留痕是持久化业务事实，不是日志。
 *
 * <p><b>为什么原因必填</b>：无原因的变更记录在复盘时等价于没有记录——只能看到
 * 「目标从 100 变成 120」，却不知道是主动上调还是被迫下调。这两个方向的管理含义完全相反。
 *
 * <p><b>20261010-chenweihua（M10 数据权限：刻意不接入）</b>：本服务不注入
 * {@code OkrDataScopeResolver}，这是<b>决定</b>而非遗漏。理由：
 * ①留痕的定位是<b>审计</b>——审计数据的价值恰恰在于完整，按部门裁剪会得到
 * 一份「看起来没问题」的残缺审计，比不做更糟；②它的接口权限是
 * {@code okr:cycle:query}（周期级配置权限），已把使用者限定在管理员范围；
 * ③方案 §4 M10 要求的是「业务数据可见性对齐」，留痕不属于业务数据。
 * 若将来把留痕开放给普通用户，必须在此处补上范围过滤，而不是靠接口权限兜底。
 *
 * <p>20261106-chenweihua：上面 ② 里的权限码已换成 {@code okr:changelog:list}（读）
 * 与 {@code okr:changelog:add}（手动补记）。写端点原先复用只读的 okr:cycle:query，
 * 等于「能看留痕的人就能伪造留痕」，故拆组；结论不变——本服务仍不做部门级裁剪。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChangeLogApplicationService {

    /**
     * 合法目标类型。
     * 20261010-chenweihua：白名单而非自由字符串——留痕要支持「查这个目标的所有变更」，
     * 自由字符串下「objective」「okr_objective」「O」三种写法会让查询必然漏数据。
     */
    private static final Set<String> TARGET_TYPES = Set.of("cycle", "objective", "key_result", "plan", "score", "blocker");

    /** change_reason 列宽（varchar(512)），见 {@link #clamp} */
    private static final int REASON_MAX_LENGTH = 512;

    /** operator_name 列宽（varchar(128)） */
    private static final int OPERATOR_NAME_MAX_LENGTH = 128;

    private final FeOkrChangeLogRepository changeLogRepository;

    /**
     * 记录一条变更。
     *
     * <p>20261010-chenweihua：beforeValue/afterValue 允许为空——新建与删除各只有一边有值。
     * 强制两边都传会逼调用方编造一个假快照，那比空值更有害。
     *
     * @param targetType  目标类型（cycle/objective/key_result/score/blocker）
     * @param targetId    目标主键
     * @param cycleId     所属周期（可空，周期自身的变更没有上级周期）
     * @param action      变更动作
     * @param fieldName   变更字段名（整体变更可空）
     * @param beforeValue 变更前快照 JSON
     * @param afterValue  变更后快照 JSON
     * @param reason      变更原因（必填）
     * @param operatorId  操作人 id
     * @param operatorName 操作人姓名
     * @return 落库后的留痕记录
     */
    @Transactional(rollbackFor = Exception.class)
    public FeOkrChangeLog record(String targetType, Long targetId, Long cycleId,
                                 ChangeActionEnum action, String fieldName,
                                 String beforeValue, String afterValue,
                                 String reason, Long operatorId, String operatorName) {
        validateTargetType(targetType);
        if (targetId == null) {
            throw new ServiceException("变更目标 id 不能为空");
        }
        if (action == null) {
            throw new ServiceException("变更动作不能为空");
        }
        if (!StringUtils.hasText(reason)) {
            // 放弃类动作也必须解释：放弃是所有动作里最需要理由的一种
            throw new ServiceException("变更原因不能为空");
        }
        // 手动补记接口把两侧快照当字符串收进来，而落库列是 jsonb：
        // JsonbTypeHandler 只改绑定方式、不校验内容，非法 JSON 要等到写库那一刻才由
        // PostgreSQL 报错，报错信息里既没有字段名也没有“哪里非法”。边界上先判，
        // 让调用方收到一句能照着改的话。自动留痕链路走 OkrChangeRecorder，永远不会走到这里失败。
        assertJsonOrEmpty(beforeValue, "变更前快照");
        assertJsonOrEmpty(afterValue, "变更后快照");

        FeOkrChangeLog entry = new FeOkrChangeLog();
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setCycleId(cycleId);
        entry.setAction(action.getCode());
        entry.setFieldName(fieldName);
        entry.setBeforeValue(beforeValue);
        entry.setAfterValue(afterValue);
        entry.setChangeReason(clamp(reason, REASON_MAX_LENGTH));
        entry.setOperatorId(operatorId);
        entry.setOperatorName(clamp(operatorName, OPERATOR_NAME_MAX_LENGTH));
        entry.setDelFlag("0");
        entry.setCreateTime(LocalDateTime.now());
        changeLogRepository.insert(entry);
        return entry;
    }

    /** 查某目标（O / KR / 周期）的变更历史，按时间倒序 */
    public List<FeOkrChangeLog> history(String targetType, Long targetId) {
        validateTargetType(targetType);
        if (targetId == null) {
            throw new ServiceException("变更目标 id 不能为空");
        }
        return changeLogRepository.selectByTarget(targetType, targetId);
    }

    /** 查某周期的全量变更（周期级审计） */
    public List<FeOkrChangeLog> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        return changeLogRepository.selectByCycleId(cycleId);
    }

    /** 分页查变更 */
    public PageResult<FeOkrChangeLog> page(int pageNum, int pageSize, Long cycleId,
                                           String targetType, Long targetId, String action) {
        if (StringUtils.hasText(targetType)) {
            validateTargetType(targetType);
        }
        return changeLogRepository.selectPage(pageNum, pageSize, cycleId, targetType, targetId, action);
    }

    private void validateTargetType(String targetType) {
        if (!StringUtils.hasText(targetType)) {
            throw new ServiceException("变更目标类型不能为空");
        }
        if (!TARGET_TYPES.contains(targetType)) {
            throw new ServiceException("非法目标类型：" + targetType);
        }
    }

    /**
     * 按列宽截断。
     *
     * <p>留痕的 reason 有两种来源：人写的业务原因，和自动生成的「字段：旧 → 新」描述。
     * 后者两侧可能是 varchar(500) 的标题（阻塞项的 resolve_desc 更是 text 无上限），
     * 拼起来必然超过 change_reason 的 varchar(512)。
     * 不截断的后果不是「留痕难看」而是<b>整条业务写操作被留痕反噬</b>：留痕与业务写同一个事务，
     * 长度超限报错会把用户正常的「保存」一起回滚——一个审计字段不该有这种威力。
     * 截断不丢信息：完整前后值始终在 before_value / after_value 两列的 jsonb 里。
     */
    private static String clamp(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 1) + "…";
    }

    /**
     * 空串放行（新建/删除本来就只有一侧有值），非空则必须是合法 JSON。
     *
     * <p>20261106-chenweihua：放行纯空白以外的所有非法文本会带来一次数据库异常，
     * 而 {@code Types.OTHER} 绑定下 PostgreSQL 的报错只说 "invalid input syntax for type json"，
     * 不带字段名——调用方收到这句话无法定位是自己哪一侧传错。
     */
    private static void assertJsonOrEmpty(String text, String label) {
        if (!StringUtils.hasText(text)) {
            return;
        }
        if (!OkrAuditJson.isValid(text)) {
            throw new ServiceException(label + "必须是合法 JSON（对象、数组或带引号的标量均可）：" + text);
        }
    }
}

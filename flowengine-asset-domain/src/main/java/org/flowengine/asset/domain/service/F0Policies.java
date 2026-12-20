package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * F0 八项的业务不变量集中校验。为什么放在领域层：这些规则与持久化、框架无关，
 * 集中声明便于单元测试，也让应用编排层只做流程不带零散 if。
 */
public final class F0Policies {

    private F0Policies() {
    }

    // ---------- F0-1 开放 API ----------
    public static final String KEY_ACTIVE = "ACTIVE";
    public static final String KEY_DISABLED = "DISABLED";

    public static void assertKeyMutable(String status) {
        if (!KEY_ACTIVE.equals(status) && !KEY_DISABLED.equals(status)) {
            throw new ServiceException("[ASSET_001] 凭据状态只能为 ACTIVE/DISABLED");
        }
    }

    /**  scopes 白名单：只有显式授权的域才能被该 Key 调用，空视为无权限。 */
    public static void assertScopeAllowed(String scopes, String required) {
        if (scopes == null || scopes.isBlank() || !scopes.contains(required)) {
            throw new ServiceException("[ASSET_003] API Key 未授权访问：" + required);
        }
    }

    // ---------- F0-2 折旧 ----------
    public static final String PERIOD_NOT_STARTED = "NOT_STARTED";
    public static final String PERIOD_RUNNING = "RUNNING";
    public static final String PERIOD_CLOSED = "CLOSED";
    public static final String DEP_PREVIEW = "PREVIEW";
    public static final String DEP_POSTED = "POSTED";

    public static void assertPeriodPostable(String status) {
        if (PERIOD_CLOSED.equals(status)) {
            throw new ServiceException("[ASSET_006] 会计期间已结账，不能计提");
        }
    }

    /** 重复计提拒绝：同一资产同一期间只能有一条 POSTED 明细。 */
    public static void assertNoDuplicatePost(boolean postedExists) {
        if (postedExists) {
            throw new ServiceException("[ASSET_009] 该资产本期已计提并过账，拒绝重复计提");
        }
    }

    public static String normalizePeriod(String period) {
        if (period == null || !period.matches("\\d{6}")) {
            throw new ServiceException("[ASSET_001] 会计期间格式应为 YYYYMM");
        }
        int month = Integer.parseInt(period.substring(4));
        if (month < 1 || month > 12) {
            throw new ServiceException("[ASSET_001] 会计期间月份应为 01~12");
        }
        return period;
    }

    // ---------- F0-3 员工自助 ----------
    public static final String SELF_PENDING = "PENDING";
    public static final String SELF_CONFIRMED = "CONFIRMED";
    public static final String SELF_CANCELLED = "CANCELLED";

    public static void assertSelfOwnership(Long assigneeId, Long loginUserId) {
        if (assigneeId == null || !assigneeId.equals(loginUserId)) {
            throw new ServiceException("[ASSET_007] 非本人任务，无权确认");
        }
    }

    // ---------- F0-4 点检 ----------
    public static final String INSP_PENDING = "PENDING";
    public static final String INSP_DONE = "DONE";
    public static final String INSP_ABNORMAL = "ABNORMAL";
    public static final String INSP_NORMAL = "NORMAL";

    public static void assertInspectionResult(String result) {
        if (!INSP_NORMAL.equals(result) && !INSP_ABNORMAL.equals(result)) {
            throw new ServiceException("[ASSET_001] 点检结果只能为 NORMAL/ABNORMAL");
        }
    }

    public static void assertCanConvertToWo(String result, String workOrderNo) {
        if (!INSP_ABNORMAL.equals(result)) {
            throw new ServiceException("[ASSET_006] 只有异常记录才能转工单");
        }
        if (workOrderNo != null && !workOrderNo.isBlank()) {
            throw new ServiceException("[ASSET_009] 该记录已转工单，拒绝重复转换");
        }
    }

    // ---------- F0-5 专项台账 ----------
    /** 到期预警窗口：从今天起 leadDays 天内到期的设备进入预警。 */
    public static LocalDate alertWindow(int leadDays) {
        if (leadDays < 0 || leadDays > 365) {
            throw new ServiceException("[ASSET_001] 预警天数应在 0~365 之间");
        }
        return LocalDate.now().plusDays(leadDays);
    }

    // ---------- F0-6 购置验收 ----------
    public static final String PO_DRAFT = "DRAFT";
    public static final String PO_PARTIAL = "PARTIAL";
    public static final String PO_ACCEPTED = "ACCEPTED";

    public static void assertAcceptable(String status) {
        if (PO_ACCEPTED.equals(status)) {
            throw new ServiceException("[ASSET_009] 订单已全部验收，拒绝重复验收");
        }
    }

    public static void assertAcceptQty(int quantity, int received, int apply) {
        if (apply <= 0) {
            throw new ServiceException("[ASSET_006] 验收数量必须为正数");
        }
        if (received + apply > quantity) {
            throw new ServiceException("[ASSET_006] 验收数量超过订购数量");
        }
    }

    /** 行金额 = 数量 × 单价，BigDecimal 计算避免精度漂移。 */
    public static BigDecimal amount(int quantity, BigDecimal unitPrice) {
        BigDecimal price = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        return price.multiply(BigDecimal.valueOf(quantity));
    }

    // ---------- F0-7 故障知识库 ----------
    public static final String KB_ACTIVE = "ACTIVE";
    public static final String KB_INACTIVE = "INACTIVE";

    public static void assertKnowledgeText(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] 知识条目" + field + "不能为空");
        }
    }

    // ---------- F0-8 盘点反写 ----------
    public static final String INV_PENDING = "PENDING";
    public static final String INV_DONE = "DONE";
    public static final String DIFF_PROFIT = "PROFIT";
    public static final String DIFF_LOSS = "LOSS";
    public static final String DIFF_LOCATION = "LOCATION";

    public static void assertDiffType(String type) {
        if (!DIFF_PROFIT.equals(type) && !DIFF_LOSS.equals(type) && !DIFF_LOCATION.equals(type)) {
            throw new ServiceException("[ASSET_001] 差异类型只能为 PROFIT/LOSS/LOCATION");
        }
    }

    public static int checkPageSize(int pageSize) {
        if (pageSize < 1 || pageSize > 200) {
            throw new ServiceException("[ASSET_001] pageSize 必须在 1~200 之间");
        }
        return pageSize;
    }
}

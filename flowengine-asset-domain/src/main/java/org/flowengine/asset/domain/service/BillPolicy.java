package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.util.Map;
import java.util.Set;

/**
 * 单据状态机。为什么放在领域层：审批/生效/冲销是业务不变量，
 * 不能靠 Controller 的 if-else 拼出来，否则不同入口会长出不同的跳转规则。
 */
public final class BillPolicy {

    public static final String DRAFT = "DRAFT";
    public static final String APPROVING = "APPROVING";
    public static final String APPROVED = "APPROVED";
    public static final String EFFECTIVE = "EFFECTIVE";
    public static final String REVERSED = "REVERSED";
    public static final String CANCELLED = "CANCELLED";
    public static final String NONE = "NONE";
    public static final String EFFECTED = "EFFECTED";

    private static final Map<String, Set<String>> ALLOWED = Map.of(
            DRAFT, Set.of(APPROVING, CANCELLED),
            APPROVING, Set.of(APPROVED, CANCELLED),
            APPROVED, Set.of(EFFECTIVE),
            EFFECTIVE, Set.of(REVERSED),
            REVERSED, Set.of(),
            CANCELLED, Set.of());

    private BillPolicy() {
    }

    /** 非法跳转直接抛业务异常，调用方无需再判断返回值 */
    public static String assertTransition(String from, String to) {
        if (from == null || !ALLOWED.getOrDefault(from, Set.of()).contains(to)) {
            throw new ServiceException("[ASSET_003] 单据状态不允许从 " + from + " 跳转到 " + to);
        }
        return to;
    }

    public static String assertKnown(String status) {
        if (status == null || !ALLOWED.containsKey(status)) {
            throw new ServiceException("[ASSET_003] 单据状态非法：" + status);
        }
        return status;
    }

    public static void assertDraft(String status) {
        if (!DRAFT.equals(status)) {
            throw new ServiceException("[ASSET_003] 仅草稿单据可编辑明细");
        }
    }
}

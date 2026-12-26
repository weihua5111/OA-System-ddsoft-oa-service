package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.enums.RcmStatus;
import org.flowengine.audit.domain.model.stat.RcmCoverage;
import org.flowengine.audit.domain.model.stat.RiskBrief;
import org.flowengine.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * RCM 规则：发布前完整性校验（每条风险必须映射控制并定义测试程序、不得重复映射）与覆盖分析口径。
 */
public final class RcmRule {

    private RcmRule() {
    }

    public static void assertPublishable(Rcm rcm, List<RcmItem> items) {
        if (rcm == null) {
            throw new ServiceException("AUD-RCM-404 控制矩阵不存在", 404);
        }
        if (RcmStatus.ARCHIVED.getCode().equals(rcm.getStatus())) {
            throw new ServiceException("AUD-RCM-409 已归档的 RCM 不可再次发布", 409);
        }
        if (items == null || items.isEmpty()) {
            throw new ServiceException("AUD-RCM-422 控制矩阵尚无明细行，不能发布", 422);
        }
        Set<String> pairs = new HashSet<>();
        for (RcmItem item : items) {
            if (isBlank(item.getRiskId())) {
                throw new ServiceException("AUD-RCM-422 存在未关联风险的明细行，不能发布", 422);
            }
            if (isBlank(item.getControlId())) {
                throw new ServiceException("AUD-RCM-422 风险 " + safe(item.getRiskCode()) + " 未映射控制，不能发布", 422);
            }
            if (isBlank(item.getTestProcedure())) {
                throw new ServiceException("AUD-RCM-422 风险 " + safe(item.getRiskCode()) + " 未定义测试程序，不能发布", 422);
            }
            if (!pairs.add(item.getRiskId() + "|" + item.getControlId())) {
                throw new ServiceException("AUD-RCM-409 风险 " + safe(item.getRiskCode()) + " 存在重复的控制映射", 409);
            }
        }
    }

    /**
     * 覆盖分析：以「纳入范围的风险清单」为分母，明细中出现的风险为分子；关键风险单独统计。
     */
    public static RcmCoverage coverage(String rcmId, List<RiskBrief> risks, List<RcmItem> items) {
        RcmCoverage result = new RcmCoverage();
        result.setRcmId(rcmId);
        List<RiskBrief> riskList = risks == null ? List.of() : risks;
        List<RcmItem> itemList = items == null ? List.of() : items;

        Map<String, Integer> itemCountByRisk = new HashMap<>();
        for (RcmItem item : itemList) {
            itemCountByRisk.merge(item.getRiskId(), 1, Integer::sum);
        }
        int covered = 0;
        int keyRisks = 0;
        int keyCovered = 0;
        int duplicated = 0;
        List<RiskBrief> uncovered = new ArrayList<>();
        for (RiskBrief risk : riskList) {
            boolean isCovered = itemCountByRisk.containsKey(risk.getId());
            boolean isKey = risk.getIsKey() != null && risk.getIsKey() == 1;
            if (isKey) {
                keyRisks++;
            }
            if (isCovered) {
                covered++;
                if (isKey) {
                    keyCovered++;
                }
                if (itemCountByRisk.get(risk.getId()) > 1) {
                    duplicated++;
                }
            } else {
                uncovered.add(risk);
            }
        }
        int total = riskList.size();
        result.setTotalRisks(total);
        result.setCoveredRisks(covered);
        result.setKeyRisks(keyRisks);
        result.setKeyCovered(keyCovered);
        result.setCoverageRate(percent(covered, total));
        result.setKeyCoverageRate(percent(keyCovered, keyRisks));
        result.setItemCount(itemList.size());
        result.setDuplicatedRisks(duplicated);
        result.setUncovered(uncovered);
        return result;
    }

    private static double percent(int part, int total) {
        if (total <= 0) {
            return 100.0;
        }
        return Math.round(part * 1000.0 / total) / 10.0;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
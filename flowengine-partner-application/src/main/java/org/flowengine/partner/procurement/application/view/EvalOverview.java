package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 专家侧标段评审概览（契约 06 卷 §6.6，附录 A EvalOverview）。
 * 20261117-chenweihua：最小集——投标家数/办法/权重文案/已打分次数/本人打分/报告；
 * 本人打分用匿名编号「投标人 {尾3位}」+ 总分，不含其他投标人名单与供应商名。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class EvalOverview {

    private String evaluationId;
    private Integer bidCount = 0;
    private String method;
    private String weightsLabel;
    private Integer scoredCount = 0;
    private List<MyScore> myScores = new ArrayList<>();
    private String report;

    /** 本人单条打分（匿名编号 + 总分） */
    @Data
    @Accessors(chain = true)
    public static class MyScore {

        private String bidLabel;
        private BigDecimal total = BigDecimal.ZERO;
    }
}
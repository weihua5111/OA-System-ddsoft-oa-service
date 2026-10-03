package org.flowengine.avue.application.summary;

/**
 * 20261003-chenweihua：G4 汇总列配置模型
 * <p>
 * 意图：一个汇总列的最小配置——对哪个 prop 做哪种聚合。
 * 来源是 avue option_json 的列扩展位 {@code summary: "sum"}（见 SummaryConfigParser）。
 */
public record SummaryColumn(String prop, String func) {
}
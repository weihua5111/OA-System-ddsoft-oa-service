package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndHomeSummary;

/**
 * 20261115-chenweihua
 * 刷新首页统计快照请求体（采集链路：{stat: HomeSummary}）。
 * 企业级口径快照；rate/demoCount 由服务端读侧口径现算，客户端携带也被忽略。
 */
public record HomeStatRefreshRequest(IndHomeSummary stat) {
}
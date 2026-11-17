package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;

/**
 * 抽取专家结果视图（契约 06 卷 §6.5.2）。20261117-chenweihua：成功文案含回避人数（评标实体无此字段），
 * 故服务返回 {evaluation, message}，控制器 R.okMsg(message, evaluation) 保持出参 R&lt;Evaluation&gt; 形状。
 */
@Data
@Accessors(chain = true)
public class DrawResult {

    private FeTenderEvaluation evaluation;

    private String message;
}
package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 投诉建议提交入参（契约 06 卷 §6.8 FeedbackInput）。
 * 20261117-chenweihua：contact/projectCode 可空；标题 trim 4–50 字、内容 trim 10–500 字（服务层校验）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class FeedbackInput {

    private String kind;
    private String title;
    private String content;
    private String contact;
    private String projectCode;
}
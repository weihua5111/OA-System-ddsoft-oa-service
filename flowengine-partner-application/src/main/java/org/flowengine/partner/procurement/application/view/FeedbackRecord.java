package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 投诉建议记录（契约 06 卷 §6.8，附录 A FeedbackRecord = FeedbackInput + id/at/status/reply?）。
 * 20261117-chenweihua：status accepted/processing/replied；reply 可空。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class FeedbackRecord {

    private String id;
    private String kind;
    private String title;
    private String content;
    private String contact;
    private String projectCode;
    private String at;
    private String status;
    private String reply;
}
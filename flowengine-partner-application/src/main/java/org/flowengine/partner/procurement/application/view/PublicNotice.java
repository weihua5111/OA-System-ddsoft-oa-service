package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.procurement.domain.model.TenderNoticeAttachment;

import java.util.List;

/**
 * 对外公告投影（契约 06 卷 §6.6 公开信息，附录 A PublicNotice）。
 * 20261117-chenweihua：服务端裁剪——不含预算/限价/内部字段；registerDeadline 有标段取标段口径、
 * 无标段取公告自带口径，结果类（candidate/result）公告无此字段。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PublicNotice {

    private String id;
    private String type;
    private String typeName;
    private String title;
    private String body;
    private String publishAt;
    private String publicityUntil;
    private String registerDeadline;
    private String projectName;
    private String projectCode;
    private String category;
    private String categoryName;
    private String lotTitle;
    private List<TenderNoticeAttachment> attachments;
    private String relatedNoticeId;
}
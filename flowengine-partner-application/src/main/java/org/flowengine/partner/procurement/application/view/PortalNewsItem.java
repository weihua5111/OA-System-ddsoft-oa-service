package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户资讯项（契约 06 卷 §6.8，附录 A PortalNewsItem）。
 * 20261117-chenweihua：tag 政策动态/平台公告/行业观察；publishAt 日期 yyyy-MM-dd，倒序。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PortalNewsItem {

    private String id;
    private String title;
    private String tag;
    private String publishAt;
    private String summary;
}
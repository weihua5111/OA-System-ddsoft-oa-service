package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 项目里程碑（附录 Milestone，fe_tender_project.milestones JSON 元素）。
 * 20261117-chenweihua：key/label/at(done 日期 yyyy-MM-dd)/done。
 */
@Data
@Accessors(chain = true)
public class TenderMilestone {
    private String key;
    private String label;
    private String at;
    private Boolean done;
}
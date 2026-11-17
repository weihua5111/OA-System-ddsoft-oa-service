package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderMilestone;

import java.util.List;

/**
 * 项目详情聚合视图（契约 06 卷 §6.5.1 GET /partner/procurement/project/{id}：项目 + 标段 + 公告 + 里程碑）。
 * 20261117-chenweihua：项目详情页一次拉全；里程碑由项目 milestones JSON 解析为模型列表。
 */
@Data
@Accessors(chain = true)
public class ProjectDetail {
    private FeTenderProject project;
    private List<FeTenderLot> lots;
    private List<FeTenderNotice> notices;
    private List<TenderMilestone> milestones;
}
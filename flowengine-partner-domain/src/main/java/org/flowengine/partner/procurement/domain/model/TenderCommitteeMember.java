package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 评标委员会成员（附录 CommitteeMember，fe_tender_evaluation.committee JSON 元素）。
 * 20261117-chenweihua：expertId(字符串雪花)/name/org/major/role(chair/member)/avoided/avoidReason?。
 * 对外专家工作台不暴露真实身份（匿名裁剪在服务层）。
 */
@Data
@Accessors(chain = true)
public class TenderCommitteeMember {
    private String expertId;
    private String name;
    private String org;
    private String major;
    private String role;
    private Boolean avoided;
    private String avoidReason;
}
package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerChannelNodeCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChannelNode;
import org.flowengine.partner.domain.query.FePartnerChannelNodeQuery;

import java.util.List;

/**
 * 渠道结构节点应用服务（契约 03 卷通用资源 channelTree / 附录 A.33，owner 档）。
 * 20261116-chenweihua：树形资源——分页只分根节点（total=根数），子孙由服务端组装；
 * 删除级联逻辑删子孙；修改时 parentId 不可变更。
 */
public interface FePartnerChannelNodeService {

    /** 根节点分页 + 子孙组装 */
    PageResult<FePartnerChannelNode> page(int pageNum, int pageSize, FePartnerChannelNodeQuery query);

    /** 详情（含子孙组装） */
    FePartnerChannelNode detail(Long id);

    /** 新增节点（parentId 可空＝根；子节点归属继承父节点），返回主键 */
    Long create(PartnerChannelNodeCmd cmd);

    /** 修改节点（parentId 不可变更） */
    void update(PartnerChannelNodeCmd cmd);

    /** 批量逻辑删除（级联子孙） */
    void remove(List<Long> ids);
}

package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChannelNode;

import java.util.Collection;
import java.util.List;

/**
 * 渠道结构节点仓储端口（契约 03 卷通用资源 channelTree / 附录 A.33，owner 档）。
 * 20261116-chenweihua：树形资源——分页只分根节点（parent_id IS NULL），total=根数；
 * 子孙由应用层用 selectAllByOwner 组装；删除级联逻辑删子孙。
 */
public interface FePartnerChannelNodeRepository {

    /** 根节点分页（owner/dept 范围由应用服务收敛后传入过滤；只查 parent_id IS NULL） */
    PageResult<FePartnerChannelNode> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                          String keyword, String level, String sort, String orderDirection);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerChannelNode selectById(Long id);

    /** 查指定父节点的直接子节点（只查未删除，create_time ASC、id ASC） */
    List<FePartnerChannelNode> selectByParentId(Long parentId);

    /** 查归属范围内的全部未删除节点（子孙组装用）；ownerId/deptId 均 null 表示不收敛 */
    List<FePartnerChannelNode> selectAllByOwner(Long ownerId, Long deptId);

    /** 新增，返回主键 */
    Long insert(FePartnerChannelNode entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerChannelNode entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
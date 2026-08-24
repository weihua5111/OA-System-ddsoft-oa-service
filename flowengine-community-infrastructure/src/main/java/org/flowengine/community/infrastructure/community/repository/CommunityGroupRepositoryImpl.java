package org.flowengine.community.infrastructure.community.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.community.aggregate.*;
import org.flowengine.community.domain.repository.community.CommunityGroupRepository;
import org.flowengine.community.infrastructure.community.mapper.*;
import org.flowengine.community.infrastructure.community.persistence.*;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 社区小组仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class CommunityGroupRepositoryImpl implements CommunityGroupRepository {

    private final CommunityGroupMapper groupMapper;
    private final CommunityGroupMemberMapper memberMapper;
    private final CommunityGroupApplyMapper applyMapper;
    private final CommunityGroupLabelMapper labelMapper;
    private final CommunityGroupLabelRelMapper labelRelMapper;
    private final CommunityGroupArticleMapper articleMapper;
    private final CommunityGroupFollowMapper followMapper;
    private final CommunityGroupDescriptionMapper descriptionMapper;

    // ==================== 小组基本操作 ====================

    @Override
    public Optional<CommunityGroup> findById(Long id) {
        CommunityGroupPO po = groupMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toGroupDomain);
    }

    @Override
    public List<CommunityGroup> findList(String keyword, String groupType, Long categoryId, String status, int offset, int limit) {
        Page<CommunityGroupPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupPO> result = groupMapper.selectGroupPage(page, keyword, groupType, categoryId, status);
        return result.getRecords().stream().map(this::toGroupDomain).collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, String groupType, Long categoryId, String status) {
        // Implementation uses MyBatis count query
        return (int) groupMapper.selectGroupPage(new Page<>(1, 1), keyword, groupType, categoryId, status).getTotal();
    }

    @Override
    public List<CommunityGroup> searchByKeyword(String keyword, int offset, int limit) {
        Page<CommunityGroupPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupPO> result = groupMapper.searchGroupPage(page, keyword);
        return result.getRecords().stream().map(this::toGroupDomain).collect(Collectors.toList());
    }

    @Override
    public List<CommunityGroup> findMyGroups(String userId, int offset, int limit) {
        Page<CommunityGroupPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupPO> result = groupMapper.selectMyGroupsPage(page, userId);
        return result.getRecords().stream().map(this::toGroupDomain).collect(Collectors.toList());
    }

    @Override
    public int countMyGroups(String userId) {
        return (int) groupMapper.selectMyGroupsPage(new Page<>(1, 1), userId).getTotal();
    }

    @Override
    public List<CommunityGroup> findHotGroups(Long categoryId, int offset, int limit) {
        Page<CommunityGroupPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupPO> result = groupMapper.selectHotGroupsPage(page, categoryId);
        return result.getRecords().stream().map(this::toGroupDomain).collect(Collectors.toList());
    }

    @Override
    public CommunityGroup save(CommunityGroup group) {
        CommunityGroupPO po = toGroupPO(group);
        if (group.getId() == null) {
            groupMapper.insert(po);
        } else {
            groupMapper.updateById(po);
        }
        return toGroupDomain(po);
    }

    @Override
    public void update(CommunityGroup group) {
        groupMapper.updateById(toGroupPO(group));
    }

    @Override
    public void deleteById(Long id) {
        groupMapper.deleteById(id);
    }

    @Override
    public void batchUpdateMemberCount(List<Long> groupIds) {
        groupMapper.batchUpdateMemberCount(groupIds);
    }

    @Override
    public void batchUpdateArticleCount(List<Long> groupIds) {
        groupMapper.batchUpdateArticleCount(groupIds);
    }

    @Override
    public void batchUpdateFollowCount(List<Long> groupIds) {
        groupMapper.batchUpdateFollowCount(groupIds);
    }

    // ==================== 小组描述 ====================

    @Override
    public Optional<CommunityGroupDescription> findDescriptionByGroupId(Long groupId) {
        CommunityGroupDescriptionPO po = descriptionMapper.selectByGroupId(groupId);
        return Optional.ofNullable(po).map(this::toDescriptionDomain);
    }

    @Override
    public CommunityGroupDescription saveDescription(CommunityGroupDescription description) {
        CommunityGroupDescriptionPO po = toDescriptionPO(description);
        if (description.getId() == null) {
            descriptionMapper.insert(po);
        } else {
            descriptionMapper.updateById(po);
        }
        return toDescriptionDomain(po);
    }

    @Override
    public void deleteDescriptionByGroupId(Long groupId) {
        descriptionMapper.delete(new LambdaQueryWrapper<CommunityGroupDescriptionPO>()
                .eq(CommunityGroupDescriptionPO::getGroupId, groupId));
    }

    // ==================== 小组成员 ====================

    @Override
    public Optional<CommunityGroupMember> findMemberById(Long id) {
        CommunityGroupMemberPO po = memberMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toMemberDomain);
    }

    @Override
    public Optional<CommunityGroupMember> findMemberByGroupAndUser(Long groupId, String userId) {
        CommunityGroupMemberPO po = memberMapper.selectByGroupAndUser(groupId, userId);
        return Optional.ofNullable(po).map(this::toMemberDomain);
    }

    @Override
    public List<CommunityGroupMember> findMembersByGroupId(Long groupId, String identity, String keyword, int offset, int limit) {
        Page<CommunityGroupMemberPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupMemberPO> result = memberMapper.selectMemberPage(page, groupId, identity, keyword);
        return result.getRecords().stream().map(this::toMemberDomain).collect(Collectors.toList());
    }

    @Override
    public int countMembers(Long groupId, String identity, String keyword) {
        return (int) memberMapper.selectMemberPage(new Page<>(1, 1), groupId, identity, keyword).getTotal();
    }

    @Override
    public int countAdmins(Long groupId) {
        return memberMapper.selectAdminCount(groupId);
    }

    @Override
    public CommunityGroupMember saveMember(CommunityGroupMember member) {
        CommunityGroupMemberPO po = toMemberPO(member);
        if (member.getId() == null) {
            memberMapper.insert(po);
        } else {
            memberMapper.updateById(po);
        }
        return toMemberDomain(po);
    }

    @Override
    public void updateMember(CommunityGroupMember member) {
        memberMapper.updateById(toMemberPO(member));
    }

    @Override
    public void deleteMemberById(Long id) {
        memberMapper.deleteById(id);
    }

    @Override
    public void deleteMembersByGroupId(Long groupId) {
        memberMapper.delete(new LambdaQueryWrapper<CommunityGroupMemberPO>()
                .eq(CommunityGroupMemberPO::getGroupId, groupId));
    }

    // ==================== 小组申请 ====================

    @Override
    public Optional<CommunityGroupApply> findApplyById(Long id) {
        CommunityGroupApplyPO po = applyMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toApplyDomain);
    }

    @Override
    public Optional<CommunityGroupApply> findApplyByGroupAndUser(Long groupId, String userId) {
        CommunityGroupApplyPO po = applyMapper.selectByGroupAndUser(groupId, userId);
        return Optional.ofNullable(po).map(this::toApplyDomain);
    }

    @Override
    public List<CommunityGroupApply> findAppliesByGroupId(Long groupId, String applyStatus, int offset, int limit) {
        Page<CommunityGroupApplyPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupApplyPO> result = applyMapper.selectApplyPage(page, groupId, applyStatus, null);
        return result.getRecords().stream().map(this::toApplyDomain).collect(Collectors.toList());
    }

    @Override
    public int countApplies(Long groupId, String applyStatus) {
        return (int) applyMapper.selectApplyPage(new Page<>(1, 1), groupId, applyStatus, null).getTotal();
    }

    @Override
    public CommunityGroupApply saveApply(CommunityGroupApply apply) {
        CommunityGroupApplyPO po = toApplyPO(apply);
        if (apply.getId() == null) {
            applyMapper.insert(po);
        } else {
            applyMapper.updateById(po);
        }
        return toApplyDomain(po);
    }

    @Override
    public void updateApply(CommunityGroupApply apply) {
        applyMapper.updateById(toApplyPO(apply));
    }

    @Override
    public void deleteAppliesByGroupId(Long groupId) {
        applyMapper.delete(new LambdaQueryWrapper<CommunityGroupApplyPO>()
                .eq(CommunityGroupApplyPO::getGroupId, groupId));
    }

    // ==================== 小组标签 ====================

    @Override
    public List<CommunityGroupLabel> findLabelsByGroupId(Long groupId) {
        return labelMapper.selectByGroupId(groupId).stream().map(this::toLabelDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<CommunityGroupLabel> findLabelById(Long id) {
        CommunityGroupLabelPO po = labelMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toLabelDomain);
    }

    @Override
    public CommunityGroupLabel saveLabel(CommunityGroupLabel label) {
        CommunityGroupLabelPO po = toLabelPO(label);
        if (label.getId() == null) {
            labelMapper.insert(po);
        } else {
            labelMapper.updateById(po);
        }
        return toLabelDomain(po);
    }

    @Override
    public void updateLabel(CommunityGroupLabel label) {
        labelMapper.updateById(toLabelPO(label));
    }

    @Override
    public void deleteLabelById(Long id) {
        labelMapper.deleteById(id);
    }

    @Override
    public void deleteLabelsByGroupId(Long groupId) {
        labelMapper.delete(new LambdaQueryWrapper<CommunityGroupLabelPO>()
                .eq(CommunityGroupLabelPO::getGroupId, groupId));
    }

    @Override
    public void deleteLabelRelationsByLabelId(Long labelId) {
        labelRelMapper.delete(new LambdaQueryWrapper<CommunityGroupLabelRelPO>()
                .eq(CommunityGroupLabelRelPO::getLabelId, labelId));
    }

    // ==================== 小组文章 ====================

    @Override
    public Optional<CommunityGroupArticle> findArticleById(Long id) {
        CommunityGroupArticlePO po = articleMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toArticleDomain);
    }

    @Override
    public Optional<CommunityGroupArticle> findArticleByGroupAndArticle(Long groupId, Long articleId) {
        CommunityGroupArticlePO po = articleMapper.selectByGroupAndArticle(groupId, articleId);
        return Optional.ofNullable(po).map(this::toArticleDomain);
    }

    @Override
    public List<CommunityGroupArticle> findPendingArticles(Long groupId, int offset, int limit) {
        Page<CommunityGroupArticlePO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupArticlePO> result = articleMapper.selectPendingArticlePage(page, groupId);
        return result.getRecords().stream().map(this::toArticleDomain).collect(Collectors.toList());
    }

    @Override
    public int countPendingArticles(Long groupId) {
        return (int) articleMapper.selectPendingArticlePage(new Page<>(1, 1), groupId).getTotal();
    }

    @Override
    public CommunityGroupArticle saveArticle(CommunityGroupArticle article) {
        CommunityGroupArticlePO po = toArticlePO(article);
        if (article.getId() == null) {
            articleMapper.insert(po);
        } else {
            articleMapper.updateById(po);
        }
        return toArticleDomain(po);
    }

    @Override
    public void updateArticle(CommunityGroupArticle article) {
        articleMapper.updateById(toArticlePO(article));
    }

    @Override
    public void deleteArticleById(Long id) {
        articleMapper.deleteById(id);
    }

    @Override
    public void deleteArticlesByGroupId(Long groupId) {
        articleMapper.delete(new LambdaQueryWrapper<CommunityGroupArticlePO>()
                .eq(CommunityGroupArticlePO::getGroupId, groupId));
    }

    // ==================== 小组关注 ====================

    @Override
    public Optional<CommunityGroupFollow> findFollowByGroupAndUser(Long groupId, String userId) {
        CommunityGroupFollowPO po = followMapper.selectByGroupAndUser(groupId, userId);
        return Optional.ofNullable(po).map(this::toFollowDomain);
    }

    @Override
    public List<CommunityGroupFollow> findFollowsByUserId(String userId, int offset, int limit) {
        Page<CommunityGroupFollowPO> page = new Page<>(offset / limit + 1, limit);
        IPage<CommunityGroupFollowPO> result = followMapper.selectFollowPage(page, userId);
        return result.getRecords().stream().map(this::toFollowDomain).collect(Collectors.toList());
    }

    @Override
    public int countFollowsByUserId(String userId) {
        return (int) followMapper.selectFollowPage(new Page<>(1, 1), userId).getTotal();
    }

    @Override
    public CommunityGroupFollow saveFollow(CommunityGroupFollow follow) {
        CommunityGroupFollowPO po = toFollowPO(follow);
        if (follow.getId() == null) {
            followMapper.insert(po);
        } else {
            followMapper.updateById(po);
        }
        return toFollowDomain(po);
    }

    @Override
    public void deleteFollowById(Long id) {
        followMapper.deleteById(id);
    }

    @Override
    public void deleteFollowsByGroupId(Long groupId) {
        followMapper.delete(new LambdaQueryWrapper<CommunityGroupFollowPO>()
                .eq(CommunityGroupFollowPO::getGroupId, groupId));
    }

    // ==================== 转换方法 ====================

    private CommunityGroup toGroupDomain(CommunityGroupPO po) {
        if (po == null) return null;
        CommunityGroup domain = new CommunityGroup();
        domain.setId(po.getId());
        domain.setGroupName(po.getGroupName());
        domain.setGroupIcon(po.getGroupIcon());
        domain.setGroupType(po.getGroupType());
        domain.setCategoryId(po.getCategoryId());
        domain.setAnnouncement(po.getAnnouncement());
        domain.setMemberCount(po.getMemberCount());
        domain.setMaxMemberCount(po.getMaxMemberCount());
        domain.setFollowCount(po.getFollowCount());
        domain.setArticleCount(po.getArticleCount());
        domain.setGroupLevel(po.getGroupLevel());
        domain.setCreateUserId(po.getCreateUserId());
        domain.setCreateUserName(po.getCreateUserName());
        domain.setStatus(po.getStatus());
        domain.setTopSort(po.getTopSort());
        domain.setHeatValue(po.getHeatValue());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupPO toGroupPO(CommunityGroup domain) {
        if (domain == null) return null;
        CommunityGroupPO po = new CommunityGroupPO();
        po.setId(domain.getId());
        po.setGroupName(domain.getGroupName());
        po.setGroupIcon(domain.getGroupIcon());
        po.setGroupType(domain.getGroupType());
        po.setCategoryId(domain.getCategoryId());
        po.setAnnouncement(domain.getAnnouncement());
        po.setMemberCount(domain.getMemberCount());
        po.setMaxMemberCount(domain.getMaxMemberCount());
        po.setFollowCount(domain.getFollowCount());
        po.setArticleCount(domain.getArticleCount());
        po.setGroupLevel(domain.getGroupLevel());
        po.setCreateUserId(domain.getCreateUserId());
        po.setCreateUserName(domain.getCreateUserName());
        po.setStatus(domain.getStatus());
        po.setTopSort(domain.getTopSort());
        po.setHeatValue(domain.getHeatValue());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private CommunityGroupDescription toDescriptionDomain(CommunityGroupDescriptionPO po) {
        if (po == null) return null;
        CommunityGroupDescription domain = new CommunityGroupDescription();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setDescription(po.getDescription());
        domain.setDescriptionHandler(po.getDescriptionHandler());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupDescriptionPO toDescriptionPO(CommunityGroupDescription domain) {
        if (domain == null) return null;
        CommunityGroupDescriptionPO po = new CommunityGroupDescriptionPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setDescription(domain.getDescription());
        po.setDescriptionHandler(domain.getDescriptionHandler());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private CommunityGroupMember toMemberDomain(CommunityGroupMemberPO po) {
        if (po == null) return null;
        CommunityGroupMember domain = new CommunityGroupMember();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setUserAvatar(po.getUserAvatar());
        domain.setIdentity(po.getIdentity());
        domain.setDiscussCount(po.getDiscussCount());
        domain.setReplyCount(po.getReplyCount());
        domain.setMuteStatus(po.getMuteStatus());
        domain.setMuteEndTime(po.getMuteEndTime());
        domain.setJoinType(po.getJoinType());
        domain.setJoinTime(po.getJoinTime());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupMemberPO toMemberPO(CommunityGroupMember domain) {
        if (domain == null) return null;
        CommunityGroupMemberPO po = new CommunityGroupMemberPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setUserAvatar(domain.getUserAvatar());
        po.setIdentity(domain.getIdentity());
        po.setDiscussCount(domain.getDiscussCount());
        po.setReplyCount(domain.getReplyCount());
        po.setMuteStatus(domain.getMuteStatus());
        po.setMuteEndTime(domain.getMuteEndTime());
        po.setJoinType(domain.getJoinType());
        po.setJoinTime(domain.getJoinTime());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private CommunityGroupApply toApplyDomain(CommunityGroupApplyPO po) {
        if (po == null) return null;
        CommunityGroupApply domain = new CommunityGroupApply();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setInvitedUserId(po.getInvitedUserId());
        domain.setInvitedUserName(po.getInvitedUserName());
        domain.setApplyType(po.getApplyType());
        domain.setApplyStatus(po.getApplyStatus());
        domain.setApplyReason(po.getApplyReason());
        domain.setHandlerId(po.getHandlerId());
        domain.setHandlerName(po.getHandlerName());
        domain.setHandleTime(po.getHandleTime());
        domain.setHandleRemark(po.getHandleRemark());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupApplyPO toApplyPO(CommunityGroupApply domain) {
        if (domain == null) return null;
        CommunityGroupApplyPO po = new CommunityGroupApplyPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setInvitedUserId(domain.getInvitedUserId());
        po.setInvitedUserName(domain.getInvitedUserName());
        po.setApplyType(domain.getApplyType());
        po.setApplyStatus(domain.getApplyStatus());
        po.setApplyReason(domain.getApplyReason());
        po.setHandlerId(domain.getHandlerId());
        po.setHandlerName(domain.getHandlerName());
        po.setHandleTime(domain.getHandleTime());
        po.setHandleRemark(domain.getHandleRemark());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private CommunityGroupLabel toLabelDomain(CommunityGroupLabelPO po) {
        if (po == null) return null;
        CommunityGroupLabel domain = new CommunityGroupLabel();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setLabelName(po.getLabelName());
        domain.setLabelColor(po.getLabelColor());
        domain.setSort(po.getSort());
        domain.setArticleCount(po.getArticleCount());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupLabelPO toLabelPO(CommunityGroupLabel domain) {
        if (domain == null) return null;
        CommunityGroupLabelPO po = new CommunityGroupLabelPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setLabelName(domain.getLabelName());
        po.setLabelColor(domain.getLabelColor());
        po.setSort(domain.getSort());
        po.setArticleCount(domain.getArticleCount());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private CommunityGroupArticle toArticleDomain(CommunityGroupArticlePO po) {
        if (po == null) return null;
        CommunityGroupArticle domain = new CommunityGroupArticle();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setArticleId(po.getArticleId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setAuditStatus(po.getAuditStatus());
        domain.setAuditorId(po.getAuditorId());
        domain.setAuditorName(po.getAuditorName());
        domain.setAuditTime(po.getAuditTime());
        domain.setAuditRemark(po.getAuditRemark());
        domain.setTopFlag(po.getTopFlag());
        domain.setTopSort(po.getTopSort());
        domain.setRecommendFlag(po.getRecommendFlag());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupArticlePO toArticlePO(CommunityGroupArticle domain) {
        if (domain == null) return null;
        CommunityGroupArticlePO po = new CommunityGroupArticlePO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setArticleId(domain.getArticleId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setAuditStatus(domain.getAuditStatus());
        po.setAuditorId(domain.getAuditorId());
        po.setAuditorName(domain.getAuditorName());
        po.setAuditTime(domain.getAuditTime());
        po.setAuditRemark(domain.getAuditRemark());
        po.setTopFlag(domain.getTopFlag());
        po.setTopSort(domain.getTopSort());
        po.setRecommendFlag(domain.getRecommendFlag());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private CommunityGroupFollow toFollowDomain(CommunityGroupFollowPO po) {
        if (po == null) return null;
        CommunityGroupFollow domain = new CommunityGroupFollow();
        domain.setId(po.getId());
        domain.setGroupId(po.getGroupId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setFollowTime(po.getFollowTime());
        domain.setTenantCode(po.getTenantCode());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private CommunityGroupFollowPO toFollowPO(CommunityGroupFollow domain) {
        if (domain == null) return null;
        CommunityGroupFollowPO po = new CommunityGroupFollowPO();
        po.setId(domain.getId());
        po.setGroupId(domain.getGroupId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setFollowTime(domain.getFollowTime());
        po.setTenantCode(domain.getTenantCode());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
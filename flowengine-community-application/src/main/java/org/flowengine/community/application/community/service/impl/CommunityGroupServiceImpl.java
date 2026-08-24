package org.flowengine.community.application.community.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.community.dto.*;
import org.flowengine.community.application.community.service.CommunityGroupService;
import org.flowengine.community.domain.model.community.aggregate.*;
import org.flowengine.community.domain.repository.community.CommunityGroupRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 社区小组服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommunityGroupServiceImpl implements CommunityGroupService {

    private final CommunityGroupRepository communityGroupRepository;

    // 成员身份常量
    private static final String IDENTITY_CREATOR = "1";
    private static final String IDENTITY_ADMIN = "2";
    private static final String IDENTITY_MEMBER = "3";

    // 申请状态常量
    private static final String STATUS_PENDING = "1";
    private static final String STATUS_REJECTED = "2";
    private static final String STATUS_APPROVED = "3";
    private static final String STATUS_MEMBER_INVITING = "4";
    private static final String STATUS_MEMBER_INVITED_AGREE = "5";
    private static final String STATUS_MEMBER_INVITED_REJECT = "6";
    private static final String STATUS_ADMIN_INVITING = "7";
    private static final String STATUS_ADMIN_INVITED_AGREE = "8";
    private static final String STATUS_ADMIN_INVITED_REJECT = "9";
    private static final String STATUS_EXISTED = "10";

    // 申请类型常量
    private static final String APPLY_TYPE_USER = "1";
    private static final String APPLY_TYPE_MEMBER_INVITE = "2";
    private static final String APPLY_TYPE_ADMIN_INVITE = "3";

    // 审核状态常量
    private static final String AUDIT_PENDING = "0";
    private static final String AUDIT_APPROVED = "1";
    private static final String AUDIT_REJECTED = "2";

    // 最大管理员数量
    private static final int MAX_ADMIN_COUNT = 10;

    @Override
    public Map<String, Object> findGroupPage(GroupQueryDTO query) {
        int offset = (query.getPageNo() - 1) * query.getPageSize();
        List<CommunityGroup> groups = communityGroupRepository.findList(
                query.getKeyword(), query.getGroupType(), query.getCategoryId(), query.getStatus(), offset, query.getPageSize());
        int total = communityGroupRepository.count(query.getKeyword(), query.getGroupType(), query.getCategoryId(), query.getStatus());

        Map<String, Object> data = new HashMap<>();
        data.put("list", convertToListItem(groups));
        data.put("total", total);
        data.put("pageNo", query.getPageNo());
        data.put("pageSize", query.getPageSize());
        return data;
    }

    @Override
    public Map<String, Object> searchGroup(String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<CommunityGroup> groups = communityGroupRepository.searchByKeyword(keyword, offset, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", convertToListItem(groups));
        data.put("total", groups.size());
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    public Map<String, Object> findMyGroups(int pageNo, int pageSize) {
        String userId = getCurrentUserId();
        int offset = (pageNo - 1) * pageSize;
        List<CommunityGroup> groups = communityGroupRepository.findMyGroups(userId, offset, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", convertToListItem(groups));
        data.put("total", communityGroupRepository.countMyGroups(userId));
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    public GroupDetailDTO getGroupDetail(Long groupId) {
        CommunityGroup group = communityGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("小组不存在"));

        Optional<CommunityGroupDescription> descriptionOpt = communityGroupRepository.findDescriptionByGroupId(groupId);
        List<CommunityGroupLabel> labels = communityGroupRepository.findLabelsByGroupId(groupId);

        String userId = getCurrentUserId();
        String userIdentity = "";
        String isFollow = "0";

        if (userId != null) {
            Optional<CommunityGroupMember> memberOpt = communityGroupRepository.findMemberByGroupAndUser(groupId, userId);
            if (memberOpt.isPresent()) {
                userIdentity = memberOpt.get().getIdentity();
            }
            Optional<CommunityGroupFollow> followOpt = communityGroupRepository.findFollowByGroupAndUser(groupId, userId);
            if (followOpt.isPresent()) {
                isFollow = "1";
            }
        }

        return GroupDetailDTO.builder()
                .id(group.getId())
                .groupName(group.getGroupName())
                .groupIcon(group.getGroupIcon())
                .groupType(group.getGroupType())
                .categoryId(group.getCategoryId())
                .description(descriptionOpt.map(CommunityGroupDescription::getDescription).orElse(null))
                .announcement(group.getAnnouncement())
                .memberCount(group.getMemberCount())
                .maxMemberCount(group.getMaxMemberCount())
                .followCount(group.getFollowCount())
                .articleCount(group.getArticleCount())
                .groupLevel(group.getGroupLevel())
                .createUserId(group.getCreateUserId())
                .createUserName(group.getCreateUserName())
                .status(group.getStatus())
                .createTime(group.getCreateTime())
                .labels(labels.stream().map(this::convertToLabelDTO).collect(Collectors.toList()))
                .userIdentity(userIdentity)
                .isFollow(isFollow)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createGroup(GroupCreateDTO dto) {
        String userId = getCurrentUserId();
        String userName = getCurrentUserName();
        LocalDateTime now = LocalDateTime.now();

        CommunityGroup group = new CommunityGroup();
        group.setGroupName(dto.getGroupName());
        group.setGroupIcon(dto.getGroupIcon());
        group.setGroupType(dto.getGroupType() != null ? dto.getGroupType() : "1");
        group.setCategoryId(dto.getCategoryId());
        group.setAnnouncement(dto.getAnnouncement());
        group.setMemberCount(1);
        group.setMaxMemberCount(dto.getMaxMemberCount() != null ? dto.getMaxMemberCount() : 100);
        group.setFollowCount(0);
        group.setArticleCount(0);
        group.setStatus("0");
        group.setCreateUserId(userId);
        group.setCreateUserName(userName);
        group.setTenantCode(getTenantCode());
        group.setCreateBy(userId);
        group.setCreateTime(now);
        group.setUpdateBy(userId);
        group.setUpdateTime(now);
        group.setDelFlag("0");

        CommunityGroup savedGroup = communityGroupRepository.save(group);

        CommunityGroupDescription description = new CommunityGroupDescription();
        description.setGroupId(savedGroup.getId());
        description.setDescription(dto.getDescription());
        description.setDescriptionHandler(stripHtml(dto.getDescription()));
        description.setTenantCode(getTenantCode());
        description.setCreateBy(userId);
        description.setCreateTime(now);
        description.setUpdateBy(userId);
        description.setUpdateTime(now);
        description.setDelFlag("0");
        communityGroupRepository.saveDescription(description);

        CommunityGroupMember member = new CommunityGroupMember();
        member.setGroupId(savedGroup.getId());
        member.setUserId(userId);
        member.setUserName(userName);
        member.setIdentity(IDENTITY_CREATOR);
        member.setJoinType("3");
        member.setJoinTime(now);
        member.setTenantCode(getTenantCode());
        member.setCreateBy(userId);
        member.setCreateTime(now);
        member.setUpdateBy(userId);
        member.setUpdateTime(now);
        member.setDelFlag("0");
        communityGroupRepository.saveMember(member);

        return savedGroup.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGroup(Long groupId, GroupUpdateDTO dto) {
        CommunityGroup group = communityGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("小组不存在"));

        if (dto.getGroupName() != null) {
            group.setGroupName(dto.getGroupName());
        }
        if (dto.getGroupIcon() != null) {
            group.setGroupIcon(dto.getGroupIcon());
        }
        if (dto.getGroupType() != null) {
            group.setGroupType(dto.getGroupType());
        }
        if (dto.getCategoryId() != null) {
            group.setCategoryId(dto.getCategoryId());
        }
        if (dto.getAnnouncement() != null) {
            group.setAnnouncement(dto.getAnnouncement());
        }
        if (dto.getMaxMemberCount() != null) {
            group.setMaxMemberCount(dto.getMaxMemberCount());
        }
        if (dto.getStatus() != null) {
            group.setStatus(dto.getStatus());
        }
        communityGroupRepository.update(group);

        if (dto.getDescription() != null) {
            Optional<CommunityGroupDescription> descriptionOpt = communityGroupRepository.findDescriptionByGroupId(groupId);
            CommunityGroupDescription description = descriptionOpt.orElse(new CommunityGroupDescription());
            description.setGroupId(groupId);
            description.setDescription(dto.getDescription());
            description.setDescriptionHandler(stripHtml(dto.getDescription()));
            description.setTenantCode(getTenantCode());
            if (description.getId() == null) {
                description.setCreateBy(getCurrentUserId());
                description.setCreateTime(LocalDateTime.now());
                description.setDelFlag("0");
            }
            description.setUpdateBy(getCurrentUserId());
            description.setUpdateTime(LocalDateTime.now());
            communityGroupRepository.saveDescription(description);
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteGroup(Long groupId) {
        String userId = getCurrentUserId();
        CommunityGroup group = communityGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("小组不存在"));

        if (!group.getCreateUserId().equals(userId)) {
            throw new ServiceException("只有创建者才能删除小组");
        }

        communityGroupRepository.deleteDescriptionByGroupId(groupId);
        communityGroupRepository.deleteMembersByGroupId(groupId);
        communityGroupRepository.deleteAppliesByGroupId(groupId);
        communityGroupRepository.deleteLabelsByGroupId(groupId);
        communityGroupRepository.deleteLabelRelationsByLabelId(groupId);
        communityGroupRepository.deleteArticlesByGroupId(groupId);
        communityGroupRepository.deleteFollowsByGroupId(groupId);
        communityGroupRepository.deleteById(groupId);

        return true;
    }

    @Override
    public Map<String, Object> findHotGroups(Long categoryId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<CommunityGroup> groups = communityGroupRepository.findHotGroups(categoryId, offset, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", convertToListItem(groups));
        data.put("total", groups.size());
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    public Map<String, Object> findMemberPage(Long groupId, String identity, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<CommunityGroupMember> members = communityGroupRepository.findMembersByGroupId(groupId, identity, keyword, offset, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", members.stream().map(this::convertToMemberDTO).collect(Collectors.toList()));
        data.put("total", communityGroupRepository.countMembers(groupId, identity, keyword));
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long applyJoinGroup(MemberApplyDTO dto) {
        String userId = getCurrentUserId();
        String userName = getCurrentUserName();
        LocalDateTime now = LocalDateTime.now();

        communityGroupRepository.findById(dto.getGroupId())
                .orElseThrow(() -> new RuntimeException("小组不存在"));

        Optional<CommunityGroupMember> existMemberOpt = communityGroupRepository.findMemberByGroupAndUser(dto.getGroupId(), userId);
        if (existMemberOpt.isPresent()) {
            throw new ServiceException("您已经是小组成员");
        }

        Optional<CommunityGroupApply> existApplyOpt = communityGroupRepository.findApplyByGroupAndUser(dto.getGroupId(), userId);
        if (existApplyOpt.isPresent()) {
            CommunityGroupApply existApply = existApplyOpt.get();
            if (STATUS_PENDING.equals(existApply.getApplyStatus()) ||
                    STATUS_MEMBER_INVITING.equals(existApply.getApplyStatus()) ||
                    STATUS_ADMIN_INVITING.equals(existApply.getApplyStatus())) {
                throw new ServiceException("您有待处理的申请，请等待处理");
            }
        }

        CommunityGroupApply apply = new CommunityGroupApply();
        apply.setGroupId(dto.getGroupId());
        apply.setUserId(userId);
        apply.setUserName(userName);
        apply.setApplyType(APPLY_TYPE_USER);
        apply.setApplyStatus(STATUS_PENDING);
        apply.setApplyReason(dto.getApplyReason());
        apply.setTenantCode(getTenantCode());
        apply.setCreateBy(userId);
        apply.setCreateTime(now);
        apply.setUpdateBy(userId);
        apply.setUpdateTime(now);
        apply.setDelFlag("0");

        CommunityGroupApply savedApply = communityGroupRepository.saveApply(apply);
        return savedApply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long inviteJoinGroup(MemberApplyDTO dto) {
        String userId = getCurrentUserId();
        String userName = getCurrentUserName();
        LocalDateTime now = LocalDateTime.now();

        if (!isGroupAdminOrCreator(dto.getGroupId(), userId)) {
            throw new ServiceException("只有管理员才能邀请成员");
        }

        Optional<CommunityGroupApply> existApplyOpt = communityGroupRepository.findApplyByGroupAndUser(dto.getGroupId(), dto.getInvitedUserId());
        if (existApplyOpt.isPresent() && STATUS_EXISTED.equals(existApplyOpt.get().getApplyStatus())) {
            throw new ServiceException("该用户已在小组中");
        }

        CommunityGroup group = communityGroupRepository.findById(dto.getGroupId())
                .orElseThrow(() -> new RuntimeException("小组不存在"));
        String applyType = userId.equals(group.getCreateUserId()) ? APPLY_TYPE_ADMIN_INVITE : APPLY_TYPE_MEMBER_INVITE;
        String applyStatus = userId.equals(group.getCreateUserId()) ? STATUS_ADMIN_INVITING : STATUS_MEMBER_INVITING;

        CommunityGroupApply apply = new CommunityGroupApply();
        apply.setGroupId(dto.getGroupId());
        apply.setUserId(dto.getInvitedUserId());
        apply.setUserName(dto.getInvitedUserName());
        apply.setInvitedUserId(userId);
        apply.setInvitedUserName(userName);
        apply.setApplyType(applyType);
        apply.setApplyStatus(applyStatus);
        apply.setApplyReason(dto.getApplyReason());
        apply.setTenantCode(getTenantCode());
        apply.setCreateBy(userId);
        apply.setCreateTime(now);
        apply.setUpdateBy(userId);
        apply.setUpdateTime(now);
        apply.setDelFlag("0");

        CommunityGroupApply savedApply = communityGroupRepository.saveApply(apply);
        return savedApply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditApply(ApplyAuditDTO dto) {
        String userId = getCurrentUserId();
        String userName = getCurrentUserName();
        LocalDateTime now = LocalDateTime.now();

        CommunityGroupApply apply = communityGroupRepository.findApplyById(dto.getApplyId())
                .orElseThrow(() -> new RuntimeException("申请记录不存在"));

        if (!isGroupAdminOrCreator(apply.getGroupId(), userId)) {
            throw new ServiceException("只有管理员才能审批");
        }

        boolean isApproved = dto.getOperate() == 1;

        String newStatus;
        if (STATUS_PENDING.equals(apply.getApplyStatus())) {
            newStatus = isApproved ? STATUS_APPROVED : STATUS_REJECTED;
        } else if (STATUS_MEMBER_INVITING.equals(apply.getApplyStatus())) {
            newStatus = isApproved ? STATUS_MEMBER_INVITED_AGREE : STATUS_MEMBER_INVITED_REJECT;
        } else if (STATUS_ADMIN_INVITING.equals(apply.getApplyStatus())) {
            newStatus = isApproved ? STATUS_ADMIN_INVITED_AGREE : STATUS_ADMIN_INVITED_REJECT;
        } else {
            throw new ServiceException("该申请状态不支持审批");
        }

        apply.setApplyStatus(newStatus);
        apply.setHandlerId(userId);
        apply.setHandlerName(userName);
        apply.setHandleTime(now);
        apply.setHandleRemark(dto.getHandleRemark());
        communityGroupRepository.updateApply(apply);

        if (isApproved && (STATUS_APPROVED.equals(newStatus) ||
                STATUS_MEMBER_INVITED_AGREE.equals(newStatus) ||
                STATUS_ADMIN_INVITED_AGREE.equals(newStatus))) {
            addMemberToGroup(apply.getGroupId(), apply.getUserId(), apply.getUserName(), IDENTITY_MEMBER);
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean quitGroup(Long groupId) {
        String userId = getCurrentUserId();
        LocalDateTime now = LocalDateTime.now();

        CommunityGroupMember member = communityGroupRepository.findMemberByGroupAndUser(groupId, userId)
                .orElseThrow(() -> new RuntimeException("您不是小组成员"));

        if (IDENTITY_CREATOR.equals(member.getIdentity())) {
            throw new ServiceException("创建者不能退出小组，请先转让小组所有权");
        }

        communityGroupRepository.deleteMemberById(member.getId());

        CommunityGroup group = communityGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("小组不存在"));
        group.setMemberCount(group.getMemberCount() - 1);
        communityGroupRepository.update(group);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeMember(Long groupId, String targetUserId) {
        String userId = getCurrentUserId();

        if (!isGroupAdminOrCreator(groupId, userId)) {
            throw new ServiceException("只有管理员才能移除成员");
        }

        CommunityGroupMember targetMember = communityGroupRepository.findMemberByGroupAndUser(groupId, targetUserId)
                .orElseThrow(() -> new RuntimeException("该用户不是小组成员"));

        if (IDENTITY_CREATOR.equals(targetMember.getIdentity())) {
            throw new ServiceException("不能移除创建者");
        }

        CommunityGroupMember operator = communityGroupRepository.findMemberByGroupAndUser(groupId, userId)
                .orElseThrow(() -> new RuntimeException("操作人不存在"));
        if (IDENTITY_ADMIN.equals(targetMember.getIdentity()) &&
                !IDENTITY_CREATOR.equals(operator.getIdentity())) {
            throw new ServiceException("只有创建者才能移除管理员");
        }

        communityGroupRepository.deleteMemberById(targetMember.getId());

        CommunityGroup group = communityGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("小组不存在"));
        group.setMemberCount(group.getMemberCount() - 1);
        communityGroupRepository.update(group);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMemberRole(MemberRoleUpdateDTO dto) {
        String userId = getCurrentUserId();
        LocalDateTime now = LocalDateTime.now();

        CommunityGroupMember member = communityGroupRepository.findMemberById(dto.getMemberId())
                .orElseThrow(() -> new RuntimeException("成员不存在"));

        CommunityGroupMember operator = communityGroupRepository.findMemberByGroupAndUser(member.getGroupId(), userId)
                .orElse(null);
        if (operator == null || !isGroupAdminOrCreator(member.getGroupId(), userId)) {
            throw new ServiceException("只有管理员才能设置成员角色");
        }

        switch (dto.getOperateType()) {
            case "1":
                String newIdentity = dto.getIdentity();
                if (IDENTITY_ADMIN.equals(newIdentity)) {
                    int adminCount = communityGroupRepository.countAdmins(member.getGroupId());
                    if (adminCount >= MAX_ADMIN_COUNT) {
                        throw new ServiceException("管理员数量已达上限");
                    }
                }
                if (IDENTITY_CREATOR.equals(newIdentity) &&
                        !IDENTITY_CREATOR.equals(operator.getIdentity())) {
                    throw new ServiceException("只有创建者才能转移所有权");
                }
                member.setIdentity(newIdentity);
                break;
            case "2":
                member.setMuteStatus("1");
                member.setMuteEndTime(dto.getMuteEndTime());
                break;
            case "3":
                member.setMuteStatus("0");
                member.setMuteEndTime(null);
                break;
            default:
                throw new ServiceException("不支持的操作类型");
        }

        communityGroupRepository.updateMember(member);
        return true;
    }

    @Override
    public Map<String, Object> findPendingApplyPage(Long groupId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<CommunityGroupApply> applies = communityGroupRepository.findAppliesByGroupId(groupId, null, offset, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", applies.stream().map(this::convertToApplyDTO).collect(Collectors.toList()));
        data.put("total", communityGroupRepository.countApplies(groupId, null));
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    public Map<String, Object> findPendingArticlePage(Long groupId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<CommunityGroupArticle> articles = communityGroupRepository.findPendingArticles(groupId, offset, pageSize);

        Map<String, Object> data = new HashMap<>();
        data.put("list", articles.stream().map(this::convertToArticleDTO).collect(Collectors.toList()));
        data.put("total", communityGroupRepository.countPendingArticles(groupId));
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditArticle(ArticleAuditDTO dto) {
        String userId = getCurrentUserId();

        if (!isGroupAdminOrCreator(dto.getArticleRelationId(), userId)) {
            throw new ServiceException("只有管理员才能审核文章");
        }

        CommunityGroupArticle article = communityGroupRepository.findArticleById(dto.getArticleRelationId())
                .orElseThrow(() -> new RuntimeException("文章不存在"));

        article.setAuditStatus(dto.getOperate() == 1 ? AUDIT_APPROVED : AUDIT_REJECTED);
        article.setAuditorId(userId);
        article.setAuditorName(getCurrentUserName());
        article.setAuditTime(LocalDateTime.now());
        article.setAuditRemark(dto.getAuditRemark());
        communityGroupRepository.updateArticle(article);

        if (dto.getOperate() == 1) {
            communityGroupRepository.batchUpdateArticleCount(Collections.singletonList(article.getGroupId()));
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArticleTop(Long groupId, Long articleId, boolean topFlag) {
        String userId = getCurrentUserId();

        if (!isGroupAdminOrCreator(groupId, userId)) {
            throw new ServiceException("只有管理员才能置顶文章");
        }

        CommunityGroupArticle article = communityGroupRepository.findArticleByGroupAndArticle(groupId, articleId)
                .orElseThrow(() -> new RuntimeException("文章不在该小组中"));

        article.setTopFlag(topFlag ? "1" : "0");
        if (topFlag) {
            article.setTopSort(0);
        }
        communityGroupRepository.updateArticle(article);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeGroupArticle(Long groupId, Long articleId) {
        String userId = getCurrentUserId();

        if (!isGroupAdminOrCreator(groupId, userId)) {
            throw new ServiceException("只有管理员才能移除文章");
        }

        CommunityGroupArticle article = communityGroupRepository.findArticleByGroupAndArticle(groupId, articleId)
                .orElseThrow(() -> new RuntimeException("文章不在该小组中"));

        communityGroupRepository.deleteArticleById(article.getId());

        if (AUDIT_APPROVED.equals(article.getAuditStatus())) {
            communityGroupRepository.batchUpdateArticleCount(Collections.singletonList(groupId));
        }

        return true;
    }

    @Override
    public List<LabelDTO> findLabels(Long groupId) {
        return communityGroupRepository.findLabelsByGroupId(groupId)
                .stream()
                .map(this::convertToLabelDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createLabel(LabelCreateDTO dto) {
        String userId = getCurrentUserId();
        LocalDateTime now = LocalDateTime.now();

        if (!isGroupAdminOrCreator(dto.getGroupId(), userId)) {
            throw new ServiceException("只有管理员才能创建标签");
        }

        CommunityGroupLabel label = new CommunityGroupLabel();
        label.setGroupId(dto.getGroupId());
        label.setLabelName(dto.getLabelName());
        label.setLabelColor(dto.getLabelColor() != null ? dto.getLabelColor() : "#1890ff");
        label.setSort(dto.getSort() != null ? dto.getSort() : 0);
        label.setArticleCount(0);
        label.setTenantCode(getTenantCode());
        label.setCreateBy(userId);
        label.setCreateTime(now);
        label.setUpdateBy(userId);
        label.setUpdateTime(now);
        label.setDelFlag("0");

        CommunityGroupLabel savedLabel = communityGroupRepository.saveLabel(label);
        return savedLabel.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLabel(Long labelId, LabelUpdateDTO dto) {
        String userId = getCurrentUserId();

        CommunityGroupLabel label = communityGroupRepository.findLabelById(labelId)
                .orElseThrow(() -> new RuntimeException("标签不存在"));

        if (!isGroupAdminOrCreator(label.getGroupId(), userId)) {
            throw new ServiceException("只有管理员才能修改标签");
        }

        if (dto.getLabelName() != null) {
            label.setLabelName(dto.getLabelName());
        }
        if (dto.getLabelColor() != null) {
            label.setLabelColor(dto.getLabelColor());
        }
        if (dto.getSort() != null) {
            label.setSort(dto.getSort());
        }
        communityGroupRepository.updateLabel(label);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLabel(Long labelId) {
        String userId = getCurrentUserId();

        CommunityGroupLabel label = communityGroupRepository.findLabelById(labelId)
                .orElseThrow(() -> new RuntimeException("标签不存在"));

        if (!isGroupAdminOrCreator(label.getGroupId(), userId)) {
            throw new ServiceException("只有管理员才能删除标签");
        }

        communityGroupRepository.deleteLabelRelationsByLabelId(labelId);
        communityGroupRepository.deleteLabelById(labelId);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean followGroup(Long groupId) {
        String userId = getCurrentUserId();
        LocalDateTime now = LocalDateTime.now();

        Optional<CommunityGroupFollow> existFollowOpt = communityGroupRepository.findFollowByGroupAndUser(groupId, userId);
        if (existFollowOpt.isPresent()) {
            throw new ServiceException("您已关注该小组");
        }

        CommunityGroupFollow follow = new CommunityGroupFollow();
        follow.setGroupId(groupId);
        follow.setUserId(userId);
        follow.setUserName(getCurrentUserName());
        follow.setFollowTime(now);
        follow.setTenantCode(getTenantCode());
        follow.setCreateBy(userId);
        follow.setCreateTime(now);
        follow.setUpdateBy(userId);
        follow.setUpdateTime(now);
        follow.setDelFlag("0");

        communityGroupRepository.saveFollow(follow);
        communityGroupRepository.batchUpdateFollowCount(Collections.singletonList(groupId));

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unfollowGroup(Long groupId) {
        String userId = getCurrentUserId();

        CommunityGroupFollow follow = communityGroupRepository.findFollowByGroupAndUser(groupId, userId)
                .orElseThrow(() -> new RuntimeException("您未关注该小组"));

        communityGroupRepository.deleteFollowById(follow.getId());
        communityGroupRepository.batchUpdateFollowCount(Collections.singletonList(groupId));

        return true;
    }

    @Override
    public Map<String, Object> findMyFollowGroups(int pageNo, int pageSize) {
        String userId = getCurrentUserId();
        int offset = (pageNo - 1) * pageSize;

        List<CommunityGroupFollow> follows = communityGroupRepository.findFollowsByUserId(userId, offset, pageSize);

        List<GroupListItemDTO> groups = new ArrayList<>();
        for (CommunityGroupFollow follow : follows) {
            CommunityGroup group = communityGroupRepository.findById(follow.getGroupId()).orElse(null);
            if (group != null) {
                Optional<CommunityGroupDescription> descriptionOpt = communityGroupRepository.findDescriptionByGroupId(group.getId());
                Optional<CommunityGroupMember> memberOpt = communityGroupRepository.findMemberByGroupAndUser(group.getId(), userId);

                groups.add(GroupListItemDTO.builder()
                        .id(group.getId())
                        .groupName(group.getGroupName())
                        .groupIcon(group.getGroupIcon())
                        .groupType(group.getGroupType())
                        .description(descriptionOpt.map(CommunityGroupDescription::getDescription).orElse(null))
                        .announcement(group.getAnnouncement())
                        .memberCount(group.getMemberCount())
                        .followCount(group.getFollowCount())
                        .articleCount(group.getArticleCount())
                        .createTime(group.getCreateTime())
                        .userIdentity(memberOpt.map(CommunityGroupMember::getIdentity).orElse(""))
                        .isFollow("1")
                        .build());
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("list", groups);
        data.put("total", communityGroupRepository.countFollowsByUserId(userId));
        data.put("pageNo", pageNo);
        data.put("pageSize", pageSize);
        return data;
    }

    @Override
    public boolean isGroupAdmin(Long groupId, String userId) {
        if (userId == null) {
            return false;
        }
        return communityGroupRepository.findMemberByGroupAndUser(groupId, userId)
                .map(member -> IDENTITY_ADMIN.equals(member.getIdentity()) || IDENTITY_CREATOR.equals(member.getIdentity()))
                .orElse(false);
    }

    @Override
    public boolean isGroupCreator(Long groupId, String userId) {
        if (userId == null) {
            return false;
        }
        return communityGroupRepository.findMemberByGroupAndUser(groupId, userId)
                .map(member -> IDENTITY_CREATOR.equals(member.getIdentity()))
                .orElse(false);
    }

    @Override
    public boolean isGroupAdminOrCreator(Long groupId, String userId) {
        return isGroupAdmin(groupId, userId);
    }

    // ==================== 私有辅助方法 ====================

    private void addMemberToGroup(Long groupId, String userId, String userName, String identity) {
        LocalDateTime now = LocalDateTime.now();

        CommunityGroupMember member = new CommunityGroupMember();
        member.setGroupId(groupId);
        member.setUserId(userId);
        member.setUserName(userName);
        member.setIdentity(identity);
        member.setJoinType("1");
        member.setJoinTime(now);
        member.setTenantCode(getTenantCode());
        member.setCreateBy(userId);
        member.setCreateTime(now);
        member.setUpdateBy(userId);
        member.setUpdateTime(now);
        member.setDelFlag("0");
        communityGroupRepository.saveMember(member);

        CommunityGroup group = communityGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("小组不存在"));
        group.setMemberCount(group.getMemberCount() + 1);
        communityGroupRepository.update(group);
    }

    private List<GroupListItemDTO> convertToListItem(List<CommunityGroup> groups) {
        if (groups == null || groups.isEmpty()) {
            return Collections.emptyList();
        }
        return groups.stream().map(g -> {
            Optional<CommunityGroupDescription> descriptionOpt = communityGroupRepository.findDescriptionByGroupId(g.getId());
            return GroupListItemDTO.builder()
                    .id(g.getId())
                    .groupName(g.getGroupName())
                    .groupIcon(g.getGroupIcon())
                    .groupType(g.getGroupType())
                    .description(descriptionOpt.map(CommunityGroupDescription::getDescription).orElse(null))
                    .announcement(g.getAnnouncement())
                    .memberCount(g.getMemberCount())
                    .followCount(g.getFollowCount())
                    .articleCount(g.getArticleCount())
                    .createTime(g.getCreateTime())
                    .build();
        }).collect(Collectors.toList());
    }

    private MemberDTO convertToMemberDTO(CommunityGroupMember member) {
        String identityName = switch (member.getIdentity()) {
            case IDENTITY_CREATOR -> "创建者";
            case IDENTITY_ADMIN -> "管理员";
            default -> "成员";
        };

        return MemberDTO.builder()
                .id(member.getId())
                .groupId(member.getGroupId())
                .userId(member.getUserId())
                .userName(member.getUserName())
                .userAvatar(member.getUserAvatar())
                .identity(member.getIdentity())
                .identityName(identityName)
                .discussCount(member.getDiscussCount())
                .replyCount(member.getReplyCount())
                .muteStatus(member.getMuteStatus())
                .muteEndTime(member.getMuteEndTime())
                .joinType(member.getJoinType())
                .joinTime(member.getJoinTime())
                .build();
    }

    private ApplyDTO convertToApplyDTO(CommunityGroupApply apply) {
        CommunityGroup group = communityGroupRepository.findById(apply.getGroupId()).orElse(null);

        String statusName = switch (apply.getApplyStatus()) {
            case STATUS_PENDING -> "申请中";
            case STATUS_REJECTED -> "已拒绝";
            case STATUS_APPROVED -> "已通过";
            case STATUS_MEMBER_INVITING -> "邀请中";
            case STATUS_MEMBER_INVITED_AGREE -> "已同意邀请";
            case STATUS_MEMBER_INVITED_REJECT -> "已拒绝邀请";
            case STATUS_ADMIN_INVITING -> "管理员邀请中";
            case STATUS_ADMIN_INVITED_AGREE -> "已接受邀请";
            case STATUS_ADMIN_INVITED_REJECT -> "已拒绝邀请";
            case STATUS_EXISTED -> "已在小组";
            default -> "未知";
        };

        return ApplyDTO.builder()
                .id(apply.getId())
                .groupId(apply.getGroupId())
                .groupName(group != null ? group.getGroupName() : null)
                .groupIcon(group != null ? group.getGroupIcon() : null)
                .userId(apply.getUserId())
                .userName(apply.getUserName())
                .invitedUserId(apply.getInvitedUserId())
                .invitedUserName(apply.getInvitedUserName())
                .applyStatus(apply.getApplyStatus())
                .statusName(statusName)
                .applyType(apply.getApplyType())
                .applyReason(apply.getApplyReason())
                .handlerName(apply.getHandlerName())
                .handleTime(apply.getHandleTime())
                .handleRemark(apply.getHandleRemark())
                .createTime(apply.getCreateTime())
                .build();
    }

    private GroupArticleDTO convertToArticleDTO(CommunityGroupArticle article) {
        String statusName = switch (article.getAuditStatus()) {
            case AUDIT_PENDING -> "待审核";
            case AUDIT_APPROVED -> "已通过";
            case AUDIT_REJECTED -> "已拒绝";
            default -> "未知";
        };

        return GroupArticleDTO.builder()
                .id(article.getId())
                .groupId(article.getGroupId())
                .articleId(article.getArticleId())
                .userId(article.getUserId())
                .userName(article.getUserName())
                .auditStatus(article.getAuditStatus())
                .statusName(statusName)
                .auditorName(article.getAuditorName())
                .auditTime(article.getAuditTime())
                .auditRemark(article.getAuditRemark())
                .topFlag(article.getTopFlag())
                .recommendFlag(article.getRecommendFlag())
                .createTime(article.getCreateTime())
                .build();
    }

    private LabelDTO convertToLabelDTO(CommunityGroupLabel label) {
        return LabelDTO.builder()
                .id(label.getId())
                .groupId(label.getGroupId())
                .labelName(label.getLabelName())
                .labelColor(label.getLabelColor())
                .sort(label.getSort())
                .articleCount(label.getArticleCount())
                .build();
    }

    private String stripHtml(String html) {
        if (html == null) {
            return null;
        }
        return html.replaceAll("<[^>]+>", "").trim();
    }

    private String getCurrentUserId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return null;
        }
    }

    private String getCurrentUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "未知用户";
        }
    }

    private String getTenantCode() {
        try {
            return "default";
        } catch (Exception e) {
            return "default";
        }
    }
}
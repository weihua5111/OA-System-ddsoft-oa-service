package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.*;

import java.util.List;
import java.util.Optional;

/**
 * 社区小组仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CommunityGroupRepository {

    // ==================== 小组基本操作 ====================

    Optional<CommunityGroup> findById(Long id);

    List<CommunityGroup> findList(String keyword, String groupType, Long categoryId, String status, int offset, int limit);

    int count(String keyword, String groupType, Long categoryId, String status);

    List<CommunityGroup> searchByKeyword(String keyword, int offset, int limit);

    List<CommunityGroup> findMyGroups(String userId, int offset, int limit);

    int countMyGroups(String userId);

    List<CommunityGroup> findHotGroups(Long categoryId, int offset, int limit);

    CommunityGroup save(CommunityGroup group);

    void update(CommunityGroup group);

    void deleteById(Long id);

    void batchUpdateMemberCount(List<Long> groupIds);

    void batchUpdateArticleCount(List<Long> groupIds);

    void batchUpdateFollowCount(List<Long> groupIds);

    // ==================== 小组描述 ====================

    Optional<CommunityGroupDescription> findDescriptionByGroupId(Long groupId);

    CommunityGroupDescription saveDescription(CommunityGroupDescription description);

    void deleteDescriptionByGroupId(Long groupId);

    // ==================== 小组成员 ====================

    Optional<CommunityGroupMember> findMemberById(Long id);

    Optional<CommunityGroupMember> findMemberByGroupAndUser(Long groupId, String userId);

    List<CommunityGroupMember> findMembersByGroupId(Long groupId, String identity, String keyword, int offset, int limit);

    int countMembers(Long groupId, String identity, String keyword);

    int countAdmins(Long groupId);

    CommunityGroupMember saveMember(CommunityGroupMember member);

    void updateMember(CommunityGroupMember member);

    void deleteMemberById(Long id);

    void deleteMembersByGroupId(Long groupId);

    // ==================== 小组申请 ====================

    Optional<CommunityGroupApply> findApplyById(Long id);

    Optional<CommunityGroupApply> findApplyByGroupAndUser(Long groupId, String userId);

    List<CommunityGroupApply> findAppliesByGroupId(Long groupId, String applyStatus, int offset, int limit);

    int countApplies(Long groupId, String applyStatus);

    CommunityGroupApply saveApply(CommunityGroupApply apply);

    void updateApply(CommunityGroupApply apply);

    void deleteAppliesByGroupId(Long groupId);

    // ==================== 小组标签 ====================

    List<CommunityGroupLabel> findLabelsByGroupId(Long groupId);

    Optional<CommunityGroupLabel> findLabelById(Long id);

    CommunityGroupLabel saveLabel(CommunityGroupLabel label);

    void updateLabel(CommunityGroupLabel label);

    void deleteLabelById(Long id);

    void deleteLabelsByGroupId(Long groupId);

    void deleteLabelRelationsByLabelId(Long labelId);

    // ==================== 小组文章 ====================

    Optional<CommunityGroupArticle> findArticleById(Long id);

    Optional<CommunityGroupArticle> findArticleByGroupAndArticle(Long groupId, Long articleId);

    List<CommunityGroupArticle> findPendingArticles(Long groupId, int offset, int limit);

    int countPendingArticles(Long groupId);

    CommunityGroupArticle saveArticle(CommunityGroupArticle article);

    void updateArticle(CommunityGroupArticle article);

    void deleteArticleById(Long id);

    void deleteArticlesByGroupId(Long groupId);

    // ==================== 小组关注 ====================

    Optional<CommunityGroupFollow> findFollowByGroupAndUser(Long groupId, String userId);

    List<CommunityGroupFollow> findFollowsByUserId(String userId, int offset, int limit);

    int countFollowsByUserId(String userId);

    CommunityGroupFollow saveFollow(CommunityGroupFollow follow);

    void deleteFollowById(Long id);

    void deleteFollowsByGroupId(Long groupId);
}
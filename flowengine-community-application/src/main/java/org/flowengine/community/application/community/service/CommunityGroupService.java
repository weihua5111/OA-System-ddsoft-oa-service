package org.flowengine.community.application.community.service;

import org.flowengine.community.application.community.dto.*;

import java.util.List;
import java.util.Map;

/**
 * 社区小组服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CommunityGroupService {

    // ==================== 小组管理 ====================

    /**
     * 分页查询小组列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    Map<String, Object> findGroupPage(GroupQueryDTO query);

    /**
     * 搜索小组
     *
     * @param keyword 关键词
     * @param pageNo  页码
     * @param pageSize 每页大小
     * @return 搜索结果
     */
    Map<String, Object> searchGroup(String keyword, int pageNo, int pageSize);

    /**
     * 获取我的小组列表
     *
     * @param pageNo  页码
     * @param pageSize 每页大小
     * @return 小组列表
     */
    Map<String, Object> findMyGroups(int pageNo, int pageSize);

    /**
     * 获取小组详情
     *
     * @param groupId 小组ID
     * @return 小组详情
     */
    GroupDetailDTO getGroupDetail(Long groupId);

    /**
     * 创建小组
     *
     * @param dto 创建信息
     * @return 小组ID
     */
    Long createGroup(GroupCreateDTO dto);

    /**
     * 更新小组信息
     *
     * @param groupId 小组ID
     * @param dto     更新信息
     * @return 是否成功
     */
    boolean updateGroup(Long groupId, GroupUpdateDTO dto);

    /**
     * 删除小组
     *
     * @param groupId 小组ID
     * @return 是否成功
     */
    boolean deleteGroup(Long groupId);

    /**
     * 获取热度排行小组
     *
     * @param categoryId 分类ID
     * @param pageNo     页码
     * @param pageSize   每页大小
     * @return 小组列表
     */
    Map<String, Object> findHotGroups(Long categoryId, int pageNo, int pageSize);

    // ==================== 成员管理 ====================

    /**
     * 获取小组成员列表
     *
     * @param groupId 小组ID
     * @param identity 身份筛选
     * @param keyword 关键词
     * @param pageNo  页码
     * @param pageSize 每页大小
     * @return 成员分页列表
     */
    Map<String, Object> findMemberPage(Long groupId, String identity, String keyword, int pageNo, int pageSize);

    /**
     * 申请加入小组
     *
     * @param dto 申请信息
     * @return 申请记录ID
     */
    Long applyJoinGroup(MemberApplyDTO dto);

    /**
     * 邀请加入小组
     *
     * @param dto 邀请信息
     * @return 邀请记录ID
     */
    Long inviteJoinGroup(MemberApplyDTO dto);

    /**
     * 审批申请
     *
     * @param dto 审批信息
     * @return 是否成功
     */
    boolean auditApply(ApplyAuditDTO dto);

    /**
     * 退出小组
     *
     * @param groupId 小组ID
     * @return 是否成功
     */
    boolean quitGroup(Long groupId);

    /**
     * 移除成员
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 是否成功
     */
    boolean removeMember(Long groupId, String userId);

    /**
     * 设置成员角色
     *
     * @param dto 角色信息
     * @return 是否成功
     */
    boolean updateMemberRole(MemberRoleUpdateDTO dto);

    /**
     * 获取待审批列表
     *
     * @param groupId 小组ID
     * @param pageNo  页码
     * @param pageSize 每页大小
     * @return 待审批列表
     */
    Map<String, Object> findPendingApplyPage(Long groupId, int pageNo, int pageSize);

    // ==================== 文章管理 ====================

    /**
     * 获取待审核文章列表
     *
     * @param groupId 小组ID
     * @param pageNo  页码
     * @param pageSize 每页大小
     * @return 待审核文章列表
     */
    Map<String, Object> findPendingArticlePage(Long groupId, int pageNo, int pageSize);

    /**
     * 审核文章
     *
     * @param dto 审核信息
     * @return 是否成功
     */
    boolean auditArticle(ArticleAuditDTO dto);

    /**
     * 置顶/取消置顶文章
     *
     * @param groupId   小组ID
     * @param articleId 文章ID
     * @param topFlag   是否置顶
     * @return 是否成功
     */
    boolean updateArticleTop(Long groupId, Long articleId, boolean topFlag);

    /**
     * 移除小组文章
     *
     * @param groupId   小组ID
     * @param articleId 文章ID
     * @return 是否成功
     */
    boolean removeGroupArticle(Long groupId, Long articleId);

    // ==================== 标签管理 ====================

    /**
     * 获取小组标签列表
     *
     * @param groupId 小组ID
     * @return 标签列表
     */
    List<LabelDTO> findLabels(Long groupId);

    /**
     * 创建标签
     *
     * @param dto 标签信息
     * @return 标签ID
     */
    Long createLabel(LabelCreateDTO dto);

    /**
     * 更新标签
     *
     * @param labelId 标签ID
     * @param dto     标签信息
     * @return 是否成功
     */
    boolean updateLabel(Long labelId, LabelUpdateDTO dto);

    /**
     * 删除标签
     *
     * @param labelId 标签ID
     * @return 是否成功
     */
    boolean deleteLabel(Long labelId);

    // ==================== 关注管理 ====================

    /**
     * 关注小组
     *
     * @param groupId 小组ID
     * @return 是否成功
     */
    boolean followGroup(Long groupId);

    /**
     * 取消关注小组
     *
     * @param groupId 小组ID
     * @return 是否成功
     */
    boolean unfollowGroup(Long groupId);

    /**
     * 获取我关注的小组列表
     *
     * @param pageNo  页码
     * @param pageSize 每页大小
     * @return 关注的小组列表
     */
    Map<String, Object> findMyFollowGroups(int pageNo, int pageSize);

    // ==================== 辅助方法 ====================

    /**
     * 检查用户是否是小组管理员
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 是否是管理员
     */
    boolean isGroupAdmin(Long groupId, String userId);

    /**
     * 检查用户是否是小组创建者
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 是否是创建者
     */
    boolean isGroupCreator(Long groupId, String userId);

    /**
     * 检查用户是否是小组管理员或创建者
     *
     * @param groupId 小组ID
     * @param userId  用户ID
     * @return 是否是管理员或创建者
     */
    boolean isGroupAdminOrCreator(Long groupId, String userId);
}

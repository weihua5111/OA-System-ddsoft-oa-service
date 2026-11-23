package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.TaskCommentCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.entity.FeCrmTaskComment;
import org.flowengine.crm.domain.repository.FeCrmTaskCommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CRM 任务评论应用服务（两级回复，免审核）。
 * 20261123-chenweihua：参照信息平台文章评论（InfoReplyServiceImpl）做同一套交互，
 * 但任务评论不做审核 —— 发表即可见。只注入 Repository 端口与任务应用服务（规范 §1.1）。
 *
 * <p>权限口径：
 * - 查看 / 发表 / 点赞 / 删除本人评论：能看任务详情就能参与（任务存在性 + 数据范围复用 taskService.detail）；
 * - 置顶 / 加精：管理员；
 * - 采纳：任务创建人或管理员；
 * - 删除他人评论：管理员。
 */
@Slf4j
@Service("crmTaskCommentApplicationService")
@RequiredArgsConstructor
public class TaskCommentApplicationService {

    private final FeCrmTaskCommentRepository commentRepository;

    /** 复用任务详情：存在性校验 + CrmScopeGuard 数据范围，评论不能绕过任务本身的可见性 */
    private final TaskApplicationService taskApplicationService;

    /** 单页最大条数 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 评论正文长度上限（与前端输入框 maxlength 同口径） */
    private static final int MAX_CONTENT_LENGTH = 500;

    /**
     * 评论分页：一级评论分页 + 整页子回复 / 点赞数 / 当前用户已赞态一次批量装配（防 N+1）。
     */
    public PageResult<FeCrmTaskComment> page(Long taskId, int pageNum, int pageSize) {
        taskApplicationService.detail(taskId);
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = pageSize <= 0 ? 20 : Math.min(pageSize, MAX_PAGE_SIZE);
        PageResult<FeCrmTaskComment> result = commentRepository.selectRootPage(taskId, safePageNum, safePageSize);
        List<FeCrmTaskComment> roots = result.getRows();
        if (roots.isEmpty()) {
            return result;
        }

        // 整页子回复一次查完再按父级分组
        List<Long> rootIds = roots.stream().map(FeCrmTaskComment::getId).toList();
        List<FeCrmTaskComment> children = commentRepository.selectChildren(taskId, rootIds);
        Map<Long, List<FeCrmTaskComment>> childrenByParent = children.stream()
                .collect(Collectors.groupingBy(FeCrmTaskComment::getReplyId));

        // 点赞数与已赞态：一级 + 二级的全部 ID 合并成两次批量查询
        List<Long> allIds = new ArrayList<>(rootIds);
        children.forEach(child -> allIds.add(child.getId()));
        Map<Long, Long> likeCounts = commentRepository.countLikes(allIds);
        Set<Long> likedIds = commentRepository.selectLikedIds(allIds, LoginHelper.getUserId());
        roots.forEach(root -> {
            fillLikeState(root, likeCounts, likedIds);
            List<FeCrmTaskComment> subs = childrenByParent.getOrDefault(root.getId(), List.of());
            subs.forEach(sub -> fillLikeState(sub, likeCounts, likedIds));
            root.setReplyChildren(subs);
        });
        return result;
    }

    /**
     * 发表评论 / 回复。
     * 20261123-chenweihua：免审核直接可见；replyId 归一到一级评论 ——
     * 回复二级评论时挂到它的一级父级下，保证永远只有两级。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long add(Long taskId, TaskCommentCmd cmd) {
        taskApplicationService.detail(taskId);
        if (cmd == null || StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("评论内容不能为空");
        }
        String content = cmd.getContent().trim();
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("评论内容不能超过" + MAX_CONTENT_LENGTH + "字");
        }
        // 附件文本必须是 JSON 数组，脏文本入库会让整个评论区前端解析失败
        String fileUrls = cmd.getFileUrls();
        if (StringUtils.isNotBlank(fileUrls) && !JSONUtil.isTypeJSONArray(fileUrls)) {
            throw new ServiceException("评论附件格式不合法");
        }
        Long replyId = null;
        if (cmd.getReplyId() != null) {
            FeCrmTaskComment parent = requireComment(cmd.getReplyId());
            if (!Objects.equals(parent.getTaskId(), taskId)) {
                throw new ServiceException("父级评论不属于该任务");
            }
            // 两级归一：父级本身是二级时，挂到它的一级父级下
            replyId = parent.getReplyId() != null ? parent.getReplyId() : parent.getId();
        }
        FeCrmTaskComment entity = new FeCrmTaskComment();
        entity.setTaskId(taskId);
        entity.setReplyId(replyId);
        // 端点带 @SaCheckPermission，此处必有登录态
        entity.setUserId(LoginHelper.getUserId());
        entity.setUserName(LoginHelper.getNickName());
        entity.setContent(content);
        entity.setFileUrls(StringUtils.isBlank(fileUrls) ? null : fileUrls);
        entity.setTopFlag("0");
        entity.setEliteFlag("0");
        entity.setIsAcception("0");
        entity.setDelFlag("0");
        return commentRepository.insert(entity);
    }

    /**
     * 删除评论：本人或管理员；一级评论级联逻辑删除其二级子回复。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long commentId) {
        FeCrmTaskComment exist = requireComment(commentId);
        Long userId = LoginHelper.getUserId();
        if (!Objects.equals(exist.getUserId(), userId) && !isAdmin()) {
            throw new ServiceException("仅本人或管理员可删除该评论");
        }
        List<Long> ids = new ArrayList<>();
        ids.add(exist.getId());
        if (exist.getReplyId() == null) {
            commentRepository.selectChildren(exist.getTaskId(), List.of(exist.getId()))
                    .forEach(child -> ids.add(child.getId()));
        }
        commentRepository.deleteByIds(ids);
    }

    /** 点赞 / 取消点赞（幂等切换），返回 1=已赞 0=已取消 */
    @Transactional(rollbackFor = Exception.class)
    public int like(Long commentId) {
        FeCrmTaskComment exist = requireComment(commentId);
        // 点赞也走任务可见性校验，防止拿评论 ID 绕过任务数据范围
        taskApplicationService.detail(exist.getTaskId());
        return commentRepository.toggleLike(commentId, LoginHelper.getUserId());
    }

    /** 置顶 / 取消置顶（管理员） */
    @Transactional(rollbackFor = Exception.class)
    public void top(Long commentId, String flag) {
        FeCrmTaskComment exist = requireModeratable(commentId, flag);
        exist.setTopFlag(flag);
        commentRepository.update(exist);
    }

    /** 加精 / 取消加精（管理员） */
    @Transactional(rollbackFor = Exception.class)
    public void elite(Long commentId, String flag) {
        FeCrmTaskComment exist = requireModeratable(commentId, flag);
        exist.setEliteFlag(flag);
        commentRepository.update(exist);
    }

    /** 采纳 / 取消采纳（任务创建人或管理员） */
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long commentId, String flag) {
        assertFlag(flag);
        FeCrmTaskComment exist = requireComment(commentId);
        FeCrmTask task = taskApplicationService.detail(exist.getTaskId());
        if (!Objects.equals(task.getCreatorId(), LoginHelper.getUserId()) && !isAdmin()) {
            throw new ServiceException("只有任务创建人可以采纳该评论");
        }
        exist.setIsAcception(flag);
        commentRepository.update(exist);
    }

    /* ---------------- 私有辅助 ---------------- */

    /** 装配单条评论的点赞数与已赞态 */
    private void fillLikeState(FeCrmTaskComment comment, Map<Long, Long> likeCounts, Set<Long> likedIds) {
        comment.setLikeNum(likeCounts.getOrDefault(comment.getId(), 0L).intValue());
        comment.setIsZan(likedIds.contains(comment.getId()) ? "1" : "0");
    }

    /** 置顶 / 加精公共校验：标志合法 + 评论存在 + 管理员 */
    private FeCrmTaskComment requireModeratable(Long commentId, String flag) {
        assertFlag(flag);
        FeCrmTaskComment exist = requireComment(commentId);
        if (!isAdmin()) {
            throw new ServiceException("仅管理员可执行该操作");
        }
        return exist;
    }

    private void assertFlag(String flag) {
        if (!"0".equals(flag) && !"1".equals(flag)) {
            throw new ServiceException("标志只能为 1（是）或 0（否）");
        }
    }

    private FeCrmTaskComment requireComment(Long commentId) {
        FeCrmTaskComment exist = commentRepository.selectById(commentId);
        if (exist == null) {
            throw new ServiceException("评论不存在或已删除");
        }
        return exist;
    }

    /** 管理员判定，与信息平台内容管理同一口径 */
    private static boolean isAdmin() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }
}
package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioComment;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioCommentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Studio 评论应用服务（DDD Application 层）
 * <p>
 * 评论有两种定位方式：绑定画布节点（nodeId）或绑定画布坐标（posX / posY）。
 * 一条顶层评论加若干回复（parentId 自关联）构成一个会话。
 *
 */
@RequiredArgsConstructor
@Service
public class StudioCommentApplicationService {

    private final StudioCommentRepository studioCommentRepository;
    /** 评论归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;
    /** 新增评论时校验页面属于指定项目 */
    private final StudioPageApplicationService studioPageApplicationService;

    /**
     * 评论正文长度上限。
     * 评论是画布上的气泡，超过这个长度在界面上已经无法阅读；
     * 不设上限则评论表可能被粘贴进来的整篇文档撑大，拖慢列表接口。
     */
    private static final int MAX_CONTENT_LENGTH = 2000;

    // ===================== 显式身份入口（AI Action 审批后以申请人身份执行） =====================

    /** 查询项目的评论列表（显式身份 + 项目/页面归属校验）。 */
    public List<StudioComment> listOwned(String tenantId, Long userId, boolean admin,
                                         Long projectId, Long pageId) {
        requireIdentity(tenantId, userId);
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        if (pageId != null) {
            StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
            if (!projectId.equals(page.getProjectId())) {
                throw new ServiceException("页面不属于指定项目");
            }
        }
        return studioCommentRepository.selectListByProject(projectId, pageId);
    }

    /** 新增评论/回复（显式身份，创建人固定为当前申请人）。 */
    @Transactional(rollbackFor = Exception.class)
    public StudioComment addOwned(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                  Long parentId, String nodeId, String content, BigDecimal posX, BigDecimal posY,
                                  String resolved) {
        requireIdentity(tenantId, userId);
        if (projectId == null || pageId == null) {
            throw new ServiceException("项目ID与页面ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        if (!projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不属于指定项目");
        }
        StudioComment entity = new StudioComment()
                .setProjectId(projectId)
                .setPageId(pageId)
                .setParentId(parentId)
                .setNodeId(nodeId)
                .setContent(content)
                .setPosX(posX)
                .setPosY(posY)
                .setResolved(resolved);
        validateContent(entity.getContent());
        checkPosition(entity);
        checkParent(entity);
        entity.setCreateBy(String.valueOf(userId));
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setResolved(StringUtils.isBlank(entity.getResolved()) ? "0" : entity.getResolved());
        studioCommentRepository.insert(entity);
        return entity;
    }

    /** 更新评论正文/解决状态（显式身份；定位与归属字段不允许修改）。 */
    @Transactional(rollbackFor = Exception.class)
    public void updateOwned(String tenantId, Long userId, boolean admin, Long id,
                            String content, String resolved) {
        requireIdentity(tenantId, userId);
        if (id == null) {
            throw new ServiceException("评论ID不能为空");
        }
        StudioComment exist = studioCommentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("评论不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
        if (StringUtils.isNotBlank(resolved) && !"0".equals(resolved) && !"1".equals(resolved)) {
            throw new ServiceException("解决状态取值非法");
        }
        if (content == null && StringUtils.isBlank(resolved)) {
            throw new ServiceException("评论内容与解决状态至少修改一项");
        }
        StudioComment patch = new StudioComment()
                .setId(exist.getId())
                .setUpdateBy(String.valueOf(userId))
                .setUpdateTime(LocalDateTime.now());
        if (content != null) {
            validateContent(content);
            patch.setContent(content);
        }
        if (StringUtils.isNotBlank(resolved)) {
            patch.setResolved(resolved);
        }
        studioCommentRepository.updateById(patch);
    }

    /** 批量删除评论（显式身份，全部评论归属校验通过后才执行，避免部分删除）。 */
    @Transactional(rollbackFor = Exception.class)
    public int deleteOwned(String tenantId, Long userId, boolean admin, List<Long> ids) {
        requireIdentity(tenantId, userId);
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的评论");
        }
        List<Long> distinct = new ArrayList<>();
        for (Long id : ids) {
            if (id == null) {
                throw new ServiceException("评论ID不能为空");
            }
            if (!distinct.contains(id)) {
                distinct.add(id);
            }
        }
        for (Long id : distinct) {
            StudioComment exist = studioCommentRepository.selectById(id);
            if (exist == null) {
                throw new ServiceException("评论不存在或已被删除");
            }
            studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
        }
        return studioCommentRepository.deleteByIds(distinct);
    }

    private static void requireIdentity(String tenantId, Long userId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioCommentApplicationService");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private static void validateContent(String content) {
        if (StringUtils.isBlank(content)) {
            throw new ServiceException("评论内容不能为空");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("评论内容不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
        }
    }

    // ===================== 查询 =====================

    /** 查询某项目的评论列表（pageId 非空时只取该页面；G4-4 校验项目归属） */
    public List<StudioComment> selectListByProject(Long projectId, Long pageId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioCommentRepository.selectListByProject(projectId, pageId);
    }

    // ===================== 写入 =====================

    /**
     * 新增评论 / 回复
     *
     * @return 新评论 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioComment entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        // 新增评论必须归属当前用户项目
        studioAccessGuard.assertAccessible(entity.getProjectId());
        if (entity.getPageId() == null) {
            throw new ServiceException("所属页面ID不能为空");
        }
        if (StringUtils.isBlank(entity.getContent())) {
            throw new ServiceException("评论内容不能为空");
        }
        if (entity.getContent().length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("评论内容不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
        }
        checkPosition(entity);
        checkParent(entity);
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setResolved(StringUtils.isBlank(entity.getResolved()) ? "0" : entity.getResolved());
        studioCommentRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 更新评论（改内容 / 标记解决）
     * <p>
     * 只允许改正文与解决状态，其余字段一律不从请求体透传。
     * 定位信息（nodeId / posX / posY）若可改，评论在协作过程中会被移到别处而丢失原有上下文；
     * 归属信息（projectId / pageId / parentId）若可改，可以让一条评论挂到别的文档或别人名下。
     * 这里用「重建待更新对象」而不是清空请求体对象 —— 后者依赖更新实现跳过 null 字段的细节，
     * 一旦底层换成全字段更新就会出现静默清空。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(StudioComment entity) {
        if (entity.getId() == null) {
            throw new ServiceException("评论ID不能为空");
        }
        StudioComment exist = studioCommentRepository.selectById(entity.getId());
        if (exist == null) {
            throw new ServiceException("评论不存在或已被删除");
        }
        // 更新前校验评论所属项目归属
        studioAccessGuard.assertAccessible(exist.getProjectId());
        if (StringUtils.isNotBlank(entity.getResolved())
                && !"0".equals(entity.getResolved())
                && !"1".equals(entity.getResolved())) {
            throw new ServiceException("解决状态取值非法");
        }
        if (entity.getContent() != null) {
            if (StringUtils.isBlank(entity.getContent())) {
                throw new ServiceException("评论内容不能为空");
            }
            if (entity.getContent().length() > MAX_CONTENT_LENGTH) {
                throw new ServiceException("评论内容不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
            }
        }
        StudioComment patch = new StudioComment()
                .setId(exist.getId())
                .setUpdateBy(LoginHelper.getUserIdStr())
                .setUpdateTime(LocalDateTime.now());
        if (entity.getContent() != null) {
            patch.setContent(entity.getContent());
        }
        if (StringUtils.isNotBlank(entity.getResolved())) {
            patch.setResolved(entity.getResolved());
        }
        studioCommentRepository.updateById(patch);
    }

    /**
     * 批量逻辑删除。顶层评论会连带回复（仓储已覆盖 parentId）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的评论");
        }
        studioAccessGuard.assertEntitiesAccessible(ids, id -> {
            StudioComment c = studioCommentRepository.selectById(id);
            return c == null ? null : c.getProjectId();
        }, "评论");
        studioCommentRepository.deleteByIds(ids);
    }

    /**
     * 删项目时级联逻辑删除该项目全部评论（G4-3）。
     * 归属校验由项目删除入口统一完成，本方法不重复校验。
     *
     * @return 删除行数
     */
    public int deleteByProjectId(Long projectId) {
        return studioCommentRepository.deleteByProjectId(projectId);
    }

    // ===================== 私有校验 =====================

    /**
     * 校验定位信息
     * <p>
     * 必须能定位到画布上的某一处，否则评论列表里会出现一条
     * 既不在节点上、也不在坐标上的记录，前端拿不到钉点位置会直接渲染到原点。
     */
    private void checkPosition(StudioComment entity) {
        boolean boundToNode = StringUtils.isNotBlank(entity.getNodeId());
        boolean boundToPoint = entity.getPosX() != null && entity.getPosY() != null;
        if (!boundToNode && !boundToPoint) {
            throw new ServiceException("评论必须绑定到节点或画布坐标");
        }
    }

    /**
     * 校验父评论
     * <p>
     * 回复必须与父评论同页。
     * 跨页回复在前端按页组装会话时永远查不出来，会成为不可见的数据。
     */
    private void checkParent(StudioComment entity) {
        if (entity.getParentId() == null) {
            return;
        }
        StudioComment parent = studioCommentRepository.selectById(entity.getParentId());
        if (parent == null) {
            throw new ServiceException("回复的评论不存在或已被删除");
        }
        if (!parent.getPageId().equals(entity.getPageId())) {
            throw new ServiceException("回复必须与父评论在同一页面");
        }
    }
}

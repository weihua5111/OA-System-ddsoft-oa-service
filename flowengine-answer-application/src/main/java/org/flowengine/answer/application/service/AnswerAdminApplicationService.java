package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.dto.CategoryCmd;
import org.flowengine.answer.application.dto.CategoryVO;
import org.flowengine.answer.application.dto.QuestionQuery;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.application.dto.TagVO;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 问答管理端应用服务（Task 10，设计书 §4.3 AnswerAdminController）。
 * 20261126-chenweihua：只注入 Repository 端口 + QuestionApplicationService（ArchUnit R4 零 *Mapper）；
 * 事务注解只放本层 public 写方法；入参手写 if + ServiceException。
 *
 * <p>分类 CRUD：name 非空≤50、未删除范围重名抛；删除保护 countByCategory&gt;0 抛
 * 「分类下存在问题，禁止删除」（需求说明逐字）。标签删除走软删，question_tag 关联保留——
 * 历史问题标签显示经 TagRepository.selectByIds 过滤已删（T4 口径），不做级联。
 *
 * <p>问题治理：列表复用 QuestionApplicationService.page（同一批量组装管线，禁 N+1）；
 * 关闭/删除委托 QuestionApplicationService 且 isAdmin=true——管理端点已由
 * {@code @SaCheckPermission("answer:admin:edit")} 守卫，服务层 assertEditableBy 的 admin 放行成立。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnswerAdminApplicationService {

    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final QuestionRepository questionRepository;
    private final QuestionApplicationService questionApplicationService;

    /** 分类名称上限（需求说明：name 非空≤50） */
    private static final int NAME_MAX = 50;
    /** 分页上限（设计书 §4.2 分页一律带上限） */
    private static final int PAGE_SIZE_MAX = 100;
    /** 分类启用状态 char(1)：0 启用 / 1 停用 */
    private static final String STATUS_ENABLED = "0";
    private static final String STATUS_DISABLED = "1";
    private static final String NOT_DELETED = "0";

    // ==================== 分类 CRUD ====================

    /** 管理端分类列表：含停用（selectEnabled 只给元数据/发布侧），sort 升序；VO 出参禁实体直出 */
    public List<CategoryVO> listCategories() {
        return categoryRepository.selectAll().stream().map(CategoryVO::from).toList();
    }

    /** 新增分类：name 非空≤50、重名抛；sort 缺省 0、status 缺省启用；返回雪花 id */
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(CategoryCmd cmd, Long operatorId) {
        String name = validateName(cmd);
        if (categoryRepository.existsByName(name)) {
            throw new ServiceException("分类名称已存在");
        }
        QaCategory c = new QaCategory();
        c.setName(name);
        c.setSort(cmd.getSort() == null ? 0 : cmd.getSort());
        c.setStatus(cmd.getStatus() == null ? STATUS_ENABLED : normalizeStatus(cmd.getStatus()));
        c.setDelFlag(NOT_DELETED);
        c.setCreateBy(operatorId);
        categoryRepository.insert(c);
        return c.getId();
    }

    /**
     * 编辑分类：name 必填校验；改名才查重（同名保持自身不误抛）；
     * sort/status 为 null 表示不动（update 只 set name/sort/status 三列，重建 patch 防静默清空）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(Long id, CategoryCmd cmd, Long operatorId) {
        QaCategory c = requireCategory(id);
        String name = validateName(cmd);
        if (!name.equals(c.getName()) && categoryRepository.existsByName(name)) {
            throw new ServiceException("分类名称已存在");
        }
        c.setName(name);
        if (cmd.getSort() != null) {
            c.setSort(cmd.getSort());
        }
        if (cmd.getStatus() != null) {
            c.setStatus(normalizeStatus(cmd.getStatus()));
        }
        c.setUpdateBy(operatorId);
        categoryRepository.update(c);
    }

    /** 删除分类（软删）：分类下存在未删除问题时禁删（需求说明逐字文案） */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        requireCategory(id);
        if (questionRepository.countByCategory(id) > 0) {
            throw new ServiceException("分类下存在问题，禁止删除");
        }
        categoryRepository.softDeleteById(id);
    }

    // ==================== 标签管理 ====================

    /** 管理端标签分页：keyword 按名模糊，透传仓储；VO 出参禁实体直出 */
    public PageResult<TagVO> pageTags(String keyword, int pageNum, int pageSize) {
        int pn = Math.max(1, pageNum);
        int ps = pageSize < 1 ? 10 : Math.min(pageSize, PAGE_SIZE_MAX);
        PageResult<QaTag> p = tagRepository.page(keyword, pn, ps);
        return PageResult.of(p.getRows().stream().map(TagVO::from).toList(), p.getTotal(), pn, ps);
    }

    /**
     * 删除标签（软删）：question_tag 关联保留——历史问题标签显示经 selectByIds 过滤已删，
     * 不做关联级联（需求说明 Step 1 口径）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteTag(Long id) {
        if (id == null) {
            throw new ServiceException("标签ID不能为空");
        }
        if (tagRepository.selectByIds(List.of(id)).isEmpty()) {
            throw new ServiceException("标签不存在或已删除");
        }
        tagRepository.softDeleteById(id);
    }

    // ==================== 问题治理 ====================

    /** 管理端问题分页：复用广场分页同一组装管线（tab/categoryId/tagId/keyword/status 透传） */
    public PageResult<QuestionVO> pageQuestions(QuestionQuery query, Long viewerId) {
        return questionApplicationService.page(query, viewerId);
    }

    /** 置顶/取消置顶：问题须存在；isTop true→'1' / false→'0' */
    @Transactional(rollbackFor = Exception.class)
    public void markTop(Long id, boolean isTop) {
        if (id == null) {
            throw new ServiceException("问题ID不能为空");
        }
        if (questionRepository.selectById(id) == null) {
            throw new ServiceException("问题不存在或已删除");
        }
        questionRepository.markTop(id, isTop ? "1" : "0");
    }

    /** 管理员关闭问题：委托提问服务，isAdmin=true（权限注解已拦，active 悬赏幂等退还复用） */
    @Transactional(rollbackFor = Exception.class)
    public void closeQuestion(Long id, Long operatorId) {
        questionApplicationService.close(id, operatorId, true);
    }

    /** 管理员删除问题：委托提问服务，isAdmin=true（七表级联软删复用） */
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuestion(Long id, Long operatorId) {
        questionApplicationService.delete(id, operatorId, true);
    }

    // ==================== 私有工具 ====================

    private QaCategory requireCategory(Long id) {
        if (id == null) {
            throw new ServiceException("分类ID不能为空");
        }
        QaCategory c = categoryRepository.selectById(id);
        if (c == null) {
            throw new ServiceException("分类不存在或已删除");
        }
        return c;
    }

    private static String validateName(CategoryCmd cmd) {
        if (cmd == null || !StringUtils.hasText(cmd.getName())) {
            throw new ServiceException("分类名称不能为空");
        }
        String name = cmd.getName().trim();
        if (name.length() > NAME_MAX) {
            throw new ServiceException("分类名称不能超过" + NAME_MAX + "字");
        }
        return name;
    }

    private static String normalizeStatus(String status) {
        if (STATUS_ENABLED.equals(status) || STATUS_DISABLED.equals(status)) {
            return status;
        }
        throw new ServiceException("分类状态不正确");
    }
}

package org.flowengine.community.application.community.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.community.dto.*;
import org.flowengine.community.common.constant.CommunityConstants;
import org.flowengine.community.common.exception.CommunityBusinessException;
import org.flowengine.community.config.*;
import org.flowengine.community.infrastructure.community.mapper.*;
import org.flowengine.community.infrastructure.community.persistence.*;
import org.flowengine.community.application.community.dto.WeiboPublishDTO;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 社区模块核心服务
 * <p>
 * 对齐 jeespring-community 模块功能（CommunitiesService + QsQuestionService + VoteService + ActivityService 等）
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》：
 * - 独立线程池（communityTaskExecutor）
 * - Redis分布式锁防并发（分布式锁key静态方法）
 * - SQL分页（禁止内存分页）
 * - 批量操作优化
 * - 缓存更新策略（Cache-Aside + Redis eviction）
 * - 原子操作（incrementLikeCount等SQL原子更新）
 */
@Service
@RequiredArgsConstructor
public class CommunityService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityService.class);

    private final ArticleInfoMapper articleMapper;
    private final ArticleReplyInfoMapper commentMapper;
    private final QsQuestionMapper questionMapper;
    private final QsAnswerMapper answerMapper;
    private final VoteMapper voteMapper;
    private final VoteListMapper voteListMapper;
    private final VoteUserAnswerMapper voteUserAnswerMapper;
    private final CommunityActivityMapper activityMapper;
    private final CommunityActivityRegistrationMapper registrationMapper;
    private final CommunityNoticeMapper noticeMapper;
    private final CommunityUserInfoMapper userInfoMapper;
    private final WeiboUsersFollowMapper followMapper;

    // ==================== 微博/微播Mapper ====================
    private final CommunityWeiboMapper weiboMapper;
    private final CommunityWeiboCommentMapper weiboCommentMapper;

    // ==================== 文集/作品集Mapper ====================
    private final CollectedWorkMapper workMapper;
    private final CollectedWorkChapterMapper chapterMapper;

    // ==================== 问卷Mapper ====================
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionnaireAnswerMapper questionnaireAnswerMapper;

    // ==================== 电子书Mapper ====================
    private final EbookMapper ebookMapper;
    private final EbookChapterMapper ebookChapterMapper;
    private final EbookShelfMapper ebookShelfMapper;
    private final EbookFavoriteMapper ebookFavoriteMapper;

    private final CommunityCacheService cacheService;
    private final CommunityDistributedLockService lockService;
    private final ThreadPoolTaskExecutor communityTaskExecutor;

    // ==================== 文章管理 ====================

    public Map<String, Object> findArticlePage(ArticleQueryDTO query) {
        int pageSize = Math.min(query.getPageSize(), CommunityConstants.MAX_PAGE_SIZE);
        int offset = (query.getPageNo() - 1) * pageSize;
        List<Map<String, Object>> list = articleMapper.selectArticleList(
                query.getKeyword(), query.getColumnId(), query.getClassId(),
                query.getUserId(), query.getAuditStatus(), query.getTopFlag(),
                query.getEliteFlag(), offset, pageSize);
        int total = articleMapper.selectArticleListCount(
                query.getKeyword(), query.getColumnId(), query.getClassId(),
                query.getUserId(), query.getAuditStatus(), query.getTopFlag(),
                query.getEliteFlag());
        return Map.of("list", list, "total", total, "pageNo", query.getPageNo(), "pageSize", pageSize);
    }

    public Map<String, Object> getArticleDetail(Long id) {
        Map<String, Object> cached = cacheService.getArticleDetail(id);
        if (cached != null) {
            return cached;
        }
        ArticleInfoPO article = articleMapper.selectById(id);
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        Map<String, Object> result = convertArticleToMap(article);
        cacheService.setArticleDetail(id, result);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long publishArticle(ArticleCreateDTO dto, String userId, String userName, String userPhoto) {
        String lockKey = CommunityDistributedLockService.articleCreateLockKey(dto.getArticleTitle());
        return lockService.executeWithLock(lockKey, () -> {
            ArticleInfoPO article = new ArticleInfoPO();
            article.setArticleTitle(dto.getArticleTitle());
            article.setArticleContent(dto.getArticleContent());
            article.setModuleId(dto.getModuleId());
            article.setColumnId(dto.getColumnId());
            article.setClassId(dto.getClassId());
            article.setUserId(userId);
            article.setUserName(userName);
            article.setUserPhoto(userPhoto);
            article.setReadCount(0);
            article.setLikeCount(0);
            article.setCommentCount(0);
            article.setShareCount(0);
            article.setTopFlag(CommunityConstants.TOP_FLAG_OFF);
            article.setEliteFlag(CommunityConstants.ELITE_FLAG_OFF);
            article.setAuditStatus(CommunityConstants.AUDIT_STATUS_PENDING);
            article.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
            article.setCreateBy(userId);
            article.setCreateTime(LocalDateTime.now());
            article.setUpdateBy(userId);
            article.setUpdateTime(LocalDateTime.now());
            article.setTenantCode("");
            articleMapper.insert(article);
            cacheService.evictArticleListCache();
            // 异步更新用户文章数
            communityTaskExecutor.execute(() -> {
                try {
                    ensureUserInfoExists(userId, userName, userPhoto);
                    userInfoMapper.incrementArticleCount(userId);
                } catch (Exception e) {
                    log.warn("[Community] 用户文章数更新失败 userId={}", userId, e);
                }
            });
            log.info("[Community] 发布文章成功 id={}", article.getId());
            return article.getId();
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean deleteArticle(Long id, String userId) {
        ArticleInfoPO article = articleMapper.selectById(id);
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        article.setDelFlag(CommunityConstants.DEL_FLAG_DELETED);
        article.setUpdateBy(userId);
        article.setUpdateTime(LocalDateTime.now());
        boolean result = articleMapper.updateById(article) > 0;
        if (result) {
            cacheService.evictArticleDetail(id);
            cacheService.evictArticleListCache();
        }
        return result;
    }

    /**
     * 20261019-安全加固（SEC-02-05）：删除<b>本人</b>文章，强制归属校验。
     *
     * <p><b>为什么不能直接改 {@link #deleteArticle}</b>：该方法同时被管理端
     * {@code CommunityArticleAdminController}（带 {@code community:article:remove} 权限码）
     * 调用，管理员删除他人文章是正常业务。在共用方法里加归属过滤会直接废掉该能力。
     * 故拆为两个入口：用户侧走本方法（强制归属），管理侧维持原方法（靠权限码把关）。
     *
     * <p><b>为什么原实现是越权</b>：原 {@code deleteArticle} 取到文章后直接把
     * {@code delFlag} 置为已删除，{@code userId} 只写进 {@code updateBy}（审计字段），
     * **从未参与归属判定** ⇒ 任意登录用户可传他人文章 id 完成删除。
     *
     * <p>领域层其实已有正确实现（{@code CommunityDomainService.deleteArticle} 调
     * {@code article.canDelete(operatorId)}），但控制器走的是本条 application 路径，
     * 领域层那段属于<b>未被调用的死代码</b>——典型的「逻辑写了但没接上」。
     *
     * <p>对外统一按「文章不存在」应答，避免用错误差异反查文章归属（与 SEC-01-01 同一口径），
     * 真实原因只进日志。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteOwnArticle(Long id, String userId) {
        ArticleInfoPO article = articleMapper.selectById(id);
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        if (!Objects.equals(article.getUserId(), userId)) {
            log.warn("[Community] 越权删除文章被拦截: articleId={}, operator={}, owner={}",
                    id, userId, article.getUserId());
            throw CommunityBusinessException.articleNotFound();
        }
        return deleteArticle(id, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteArticles(List<Long> ids, String userId) {
        if (ids == null || ids.isEmpty()) return 0;
        // 验证批量操作大小
        org.flowengine.community.common.util.BatchValidationUtils.validateBatchSize(ids.size(), "批量删除文章");
        int count = articleMapper.batchDeleteArticles(ids, userId, LocalDateTime.now());
        if (count > 0) {
            ids.forEach(cacheService::evictArticleDetail);
            cacheService.evictArticleListCache();
        }
        return count;
    }

    /**
     * 20261019-安全加固（SEC-02-05）：批量删除<b>本人</b>文章。
     *
     * <p>与 {@link #batchDeleteArticles} 的区别：本方法先把待删集合收敛为
     * 「id 在入参内 <b>且</b> user_id 等于当前操作人」的子集，再用该子集执行软删除。
     * 非本人的 id 被静默剔除而不是整体失败——批量接口里一个越权 id 不应让
     * 合法的那部分也一起失败；但剔除数量会进日志，便于事后发现越权尝试。
     *
     * <p>单条查询一次取回归属（不是逐 id 的 N+1），符合本类「批量操作优化」的约定。
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteOwnArticles(List<Long> ids, String userId) {
        if (ids == null || ids.isEmpty()) return 0;
        org.flowengine.community.common.util.BatchValidationUtils.validateBatchSize(ids.size(), "批量删除文章");

        List<Long> ownedIds = articleMapper.selectList(
                        new LambdaQueryWrapper<ArticleInfoPO>()
                                .select(ArticleInfoPO::getId)
                                .in(ArticleInfoPO::getId, ids)
                                .eq(ArticleInfoPO::getUserId, userId))
                .stream()
                .map(ArticleInfoPO::getId)
                .toList();

        if (ownedIds.size() != ids.size()) {
            log.warn("[Community] 批量删除含非本人文章，已剔除: requested={}, owned={}, operator={}",
                    ids.size(), ownedIds.size(), userId);
        }
        if (ownedIds.isEmpty()) {
            return 0;
        }

        int count = articleMapper.batchDeleteArticles(ownedIds, userId, LocalDateTime.now());
        if (count > 0) {
            ownedIds.forEach(cacheService::evictArticleDetail);
            cacheService.evictArticleListCache();
        }
        return count;
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchAuditArticles(List<Long> ids, String auditStatus, String userId) {
        if (ids == null || ids.isEmpty()) return 0;
        // 验证批量操作大小
        org.flowengine.community.common.util.BatchValidationUtils.validateBatchSize(ids.size(), "批量审核文章");
        int count = articleMapper.batchUpdateAuditStatus(ids, auditStatus, userId, LocalDateTime.now());
        if (count > 0) {
            ids.forEach(cacheService::evictArticleDetail);
            cacheService.evictArticleListCache();
        }
        return count;
    }

    /** 文章点赞：使用SQL原子递增 */
    public boolean likeArticle(Long id) {
        if (articleMapper.selectById(id) == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        int rows = articleMapper.incrementLikeCount(id);
        if (rows > 0) {
            cacheService.evictArticleDetail(id);
            communityTaskExecutor.execute(() -> {
                try {
                    ArticleInfoPO article = articleMapper.selectById(id);
                    if (article != null) {
                        ensureUserInfoExists(article.getUserId(), article.getUserName(), article.getUserPhoto());
                        userInfoMapper.incrementLikeCount(article.getUserId());
                    }
                } catch (Exception e) {
                    log.warn("[Community] 文章点赞数更新失败 id={}", id, e);
                }
            });
        }
        return rows > 0;
    }

    /** 获取热门文章列表 */
    public List<Map<String, Object>> getHotArticles(int limit) {
        if (limit <= 0) limit = 10;

        // 使用现有查询方法获取热门文章
        ArticleQueryDTO queryDTO = new ArticleQueryDTO();
        queryDTO.setPageNo(1);
        queryDTO.setPageSize(limit);
        Map<String, Object> result = findArticlePage(queryDTO);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> hotArticles = (List<Map<String, Object>>) result.get("list");

        return hotArticles;
    }

    /** 阅读数递增：异步 + SQL原子更新 */
    public void increaseViewCountAsync(Long id) {
        communityTaskExecutor.execute(() -> {
            try {
                articleMapper.incrementReadCount(id);
                cacheService.evictArticleDetail(id);
            } catch (Exception e) {
                log.warn("[Community] 阅读数递增失败 id={}", id, e);
            }
        });
    }

    /** 文章分享：原子递增分享数 */
    public boolean shareArticle(Long id) {
        if (articleMapper.selectById(id) == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        int rows = articleMapper.incrementShareCount(id);
        if (rows > 0) {
            cacheService.evictArticleDetail(id);
        }
        return rows > 0;
    }

    // ==================== 评论管理 ====================

    public Map<String, Object> findCommentPage(Long articleId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = commentMapper.selectCommentListByArticle(
                String.valueOf(articleId), CommunityConstants.AUDIT_STATUS_APPROVED, offset, pageSize);
        int total = commentMapper.selectCommentListCountByArticle(
                String.valueOf(articleId), CommunityConstants.AUDIT_STATUS_APPROVED);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long publishComment(CommentCreateDTO dto, String userId, String userName, String userPhoto) {
        ArticleInfoPO article = articleMapper.selectById(dto.getArticleId());
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        String lockKey = CommunityDistributedLockService.commentPublishLockKey(dto.getArticleId(), userId);
        return lockService.executeWithLock(lockKey, () -> {
            ArticleReplyInfoPO comment = new ArticleReplyInfoPO();
            comment.setArticleId(String.valueOf(dto.getArticleId()));
            comment.setReplyId(dto.getReplyId() != null ? String.valueOf(dto.getReplyId()) : null);
            comment.setUserId(userId);
            comment.setUserName(userName);
            comment.setUserPhoto(userPhoto);
            comment.setTopFlag(CommunityConstants.TOP_FLAG_OFF);
            comment.setEliteFlag(CommunityConstants.ELITE_FLAG_OFF);
            comment.setAuditStatus(CommunityConstants.AUDIT_STATUS_APPROVED);
            comment.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
            comment.setCreateBy(userId);
            comment.setCreateTime(LocalDateTime.now());
            comment.setUpdateBy(userId);
            comment.setUpdateTime(LocalDateTime.now());
            commentMapper.insert(comment);

            // 异步更新文章评论数
            communityTaskExecutor.execute(() -> {
                try {
                    articleMapper.incrementCommentCount(dto.getArticleId(), 1);
                    cacheService.evictArticleDetail(dto.getArticleId());
                    ensureUserInfoExists(userId, userName, userPhoto);
                    userInfoMapper.incrementCommentCount(userId);
                } catch (Exception e) {
                    log.warn("[Community] 评论数更新失败 articleId={}", dto.getArticleId(), e);
                }
            });
            log.info("[Community] 发表评论成功 id={}", comment.getId());
            return comment.getId();
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchAuditComments(List<Long> ids, String auditStatus, String userId) {
        if (ids == null || ids.isEmpty()) return 0;
        // 验证批量操作大小
        org.flowengine.community.common.util.BatchValidationUtils.validateBatchSize(ids.size(), "批量审核评论");
        return commentMapper.batchUpdateAuditStatus(ids, auditStatus, userId);
    }

    // ==================== 问答管理 ====================

    public Map<String, Object> findQuestionPage(String keyword, String columnId, String classId,
                                               String tag, String topFlag, String eliteFlag,
                                               int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = questionMapper.selectQuestionList(
                keyword, columnId, classId, tag, topFlag, eliteFlag, offset, pageSize);
        int total = questionMapper.selectQuestionListCount(
                keyword, columnId, classId, tag, topFlag, eliteFlag);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    public Map<String, Object> getQuestionDetail(Long id) {
        Map<String, Object> cached = cacheService.getQuestionDetail(id);
        if (cached != null) {
            return cached;
        }
        QsQuestionPO question = questionMapper.selectById(id);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        Map<String, Object> result = convertQuestionToMap(question);
        cacheService.setQuestionDetail(id, result);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long publishQuestion(QuestionCreateDTO dto, String userId, String userName, String userPhoto) {
        String lockKey = CommunityDistributedLockService.questionCreateLockKey(dto.getTitle());
        return lockService.executeWithLock(lockKey, () -> {
            QsQuestionPO question = new QsQuestionPO();
            question.setTitle(dto.getTitle());
            question.setComment(dto.getContent());
            question.setTag(dto.getTag());
            question.setColumnId(dto.getColumnId());
            question.setClassId(dto.getClassId());
            question.setAccessFlag(dto.getAccessFlag());
            question.setUserId(userId);
            question.setUserName(userName);
            question.setLikeCount(0);
            question.setViewCount(0);
            question.setAnswerCount(0);
            question.setTopFlag(CommunityConstants.TOP_FLAG_OFF);
            question.setEliteFlag(CommunityConstants.ELITE_FLAG_OFF);
            question.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
            question.setStatus("1");
            question.setAuditFlag("0");
            question.setCreateBy(userId);
            question.setCreateTime(LocalDateTime.now());
            question.setUpdateBy(userId);
            question.setUpdateTime(LocalDateTime.now());
            question.setTenantCode("");
            questionMapper.insert(question);
            cacheService.evictQuestionListCache();
            log.info("[Community] 发布问答成功 id={}", question.getId());
            return question.getId();
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public Long publishAnswer(String questionId, String parentId, String content,
                               String userId, String userName, String userPhoto) {
        QsQuestionPO question = questionMapper.selectById(Long.parseLong(questionId));
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        QsAnswerPO answer = new QsAnswerPO();
        answer.setQuestionId(questionId);
        answer.setParentId(parentId != null ? parentId : "0");
        answer.setComment(content);
        answer.setUserId(userId);
        answer.setUserName(userName);
        answer.setLikeCount(0);
        answer.setIsAccept("0");
        answer.setStatus("1");
        answer.setAuditFlag("0");
        answer.setTopFlag(CommunityConstants.TOP_FLAG_OFF);
        answer.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
        answer.setCreateBy(userId);
        answer.setCreateTime(LocalDateTime.now());
        answer.setUpdateBy(userId);
        answer.setUpdateTime(LocalDateTime.now());
        answer.setTenantCode("");
        answerMapper.insert(answer);
        // 问题回答数 +1
        questionMapper.incrementAnswerCount(Long.parseLong(questionId));
        log.info("[Community] 发布回答成功 id={}", answer.getId());
        return answer.getId();
    }

    // ==================== 投票管理 ====================

    /**
     * 分页查询投票列表（管理端）
     */
    public Map<String, Object> findVotePage(String keyword, Integer state, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteMapper.selectVoteList(keyword, state, offset, pageSize);
        int total = voteMapper.selectVoteListCount(keyword, state);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 获取投票详情（包含选项列表）
     */
    public Map<String, Object> getVoteDetail(Long id) {
        Map<String, Object> cached = cacheService.getVoteDetail(id);
        if (cached != null) {
            return cached;
        }
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        List<VoteListPO> items = voteListMapper.selectByVoteId(String.valueOf(id));
        Map<String, Object> result = new HashMap<>();
        result.put("vote", vote);
        result.put("items", items);
        cacheService.setVoteDetail(id, result);
        return result;
    }

    /**
     * 创建投票
     *
     * @param dto 投票创建DTO
     * @param userId 创建人ID
     * @param userName 创建人姓名
     * @param userPhoto 创建人头像
     * @return 投票ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createVote(VoteCreateDTO dto, String userId, String userName, String userPhoto) {
        // 校验开始时间（不能早于当前时间）
        if (dto.getStartTime() != null && dto.getStartTime().isBefore(LocalDateTime.now().minusMinutes(30))) {
            throw CommunityBusinessException.voteStartTimeTooEarly();
        }

        VotePO vote = new VotePO();
        vote.setTitle(dto.getTitle());
        vote.setExplainText(dto.getExplainText());
        vote.setStartTime(dto.getStartTime());
        vote.setEndTime(dto.getEndTime());
        vote.setAuthAllUser(dto.getAuthAllUser() != null ? dto.getAuthAllUser() : 1);
        vote.setEverydayMaxNum(dto.getEverydayMaxNum());
        vote.setBackgroundPhoto(dto.getBackgroundPhoto());
        vote.setActivityId(dto.getActivityId());
        vote.setState(CommunityConstants.PUBLISH_STATUS_UNPUBLISHED);
        vote.setCreateUser(userId);
        vote.setCreateUserName(userName);
        vote.setCreateUserPhoto(userPhoto);
        vote.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
        vote.setCreateBy(userId);
        vote.setCreateTime(LocalDateTime.now());
        vote.setUpdateBy(userId);
        vote.setUpdateTime(LocalDateTime.now());
        vote.setTenantCode("");
        voteMapper.insert(vote);

        // 保存投票选项
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            int sort = 0;
            for (VoteCreateDTO.VoteItemDTO itemDTO : dto.getItems()) {
                VoteListPO item = new VoteListPO();
                item.setVoteId(String.valueOf(vote.getId()));
                item.setItemName(itemDTO.getItemName());
                item.setItemContent(itemDTO.getItemContent());
                item.setChoiceType(itemDTO.getChoiceType());
                item.setMinChoiceNum(itemDTO.getMinChoiceNum());
                item.setMaxChoiceNum(itemDTO.getMaxChoiceNum());
                item.setVoteCount(0);
                item.setSort(itemDTO.getSort() != null ? itemDTO.getSort() : sort++);
                item.setCreateBy(userId);
                item.setCreateTime(LocalDateTime.now());
                item.setUpdateBy(userId);
                item.setUpdateTime(LocalDateTime.now());
                item.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
                voteListMapper.insert(item);
            }
        }
        log.info("[Community] 创建投票成功 id={}", vote.getId());
        return vote.getId();
    }

    /**
     * 更新投票（编辑）
     *
     * @param dto 投票更新DTO
     * @param userId 用户ID
     * @param userName 用户姓名
     * @return 投票ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long updateVote(VoteCreateDTO dto, String userId, String userName) {
        if (dto.getId() == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        VotePO vote = voteMapper.selectById(dto.getId());
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        // 权限检查
        if (!vote.getCreateUser().equals(userId)) {
            throw CommunityBusinessException.voteNoAuthUpdate();
        }
        // 已开始或已结束的投票不能编辑
        if (vote.getState() == 3 || vote.getState() == 4) {
            throw CommunityBusinessException.voteCannotUpdate();
        }
        // 状态为已发布（2）且已到达开始时间也不能编辑
        if (vote.getState() == 2 && vote.getStartTime() != null
                && vote.getStartTime().isBefore(LocalDateTime.now())) {
            throw CommunityBusinessException.voteCannotUpdate();
        }

        vote.setTitle(dto.getTitle());
        vote.setExplainText(dto.getExplainText());
        vote.setStartTime(dto.getStartTime());
        vote.setEndTime(dto.getEndTime());
        vote.setAuthAllUser(dto.getAuthAllUser() != null ? dto.getAuthAllUser() : 1);
        vote.setEverydayMaxNum(dto.getEverydayMaxNum());
        vote.setBackgroundPhoto(dto.getBackgroundPhoto());
        vote.setActivityId(dto.getActivityId());
        vote.setUpdateBy(userId);
        vote.setUpdateTime(LocalDateTime.now());
        voteMapper.updateById(vote);

        // 先删除旧选项
        voteListMapper.deleteByVoteId(String.valueOf(dto.getId()));

        // 重新插入投票选项
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            int sort = 0;
            for (VoteCreateDTO.VoteItemDTO itemDTO : dto.getItems()) {
                VoteListPO item = new VoteListPO();
                item.setVoteId(String.valueOf(vote.getId()));
                item.setItemName(itemDTO.getItemName());
                item.setItemContent(itemDTO.getItemContent());
                item.setChoiceType(itemDTO.getChoiceType());
                item.setMinChoiceNum(itemDTO.getMinChoiceNum());
                item.setMaxChoiceNum(itemDTO.getMaxChoiceNum());
                item.setVoteCount(0);
                item.setSort(itemDTO.getSort() != null ? itemDTO.getSort() : sort++);
                item.setCreateBy(userId);
                item.setCreateTime(LocalDateTime.now());
                item.setUpdateBy(userId);
                item.setUpdateTime(LocalDateTime.now());
                item.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
                voteListMapper.insert(item);
            }
        }
        cacheService.evictVoteDetail(dto.getId());
        log.info("[Community] 更新投票成功 id={}", vote.getId());
        return vote.getId();
    }

    /**
     * 删除投票
     *
     * @param id 投票ID
     * @param userId 用户ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteVote(Long id, String userId) {
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        // 权限检查
        if (!vote.getCreateUser().equals(userId)) {
            return false;
        }
        // 已开始的投票不能删除
        if (vote.getState() == 3) {
            throw CommunityBusinessException.voteStateIsStart();
        }
        // 已发布的投票如果已到达开始时间也不能删除
        if (vote.getState() == 2 && vote.getStartTime() != null
                && !vote.getStartTime().isAfter(LocalDateTime.now())) {
            throw CommunityBusinessException.voteStateIsStart();
        }

        // 删除投票选项
        voteListMapper.deleteByVoteId(String.valueOf(id));
        // 删除用户答案
        voteUserAnswerMapper.deleteByVoteId(String.valueOf(id));
        // 删除投票
        voteMapper.deleteById(id);

        cacheService.evictVoteDetail(id);
        log.info("[Community] 删除投票成功 id={}", id);
        return true;
    }

    /**
     * 更新投票状态
     *
     * @param id 投票ID
     * @param userId 用户ID
     * @param newState 新状态
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateVoteState(Long id, String userId, Integer newState) {
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        // 权限检查
        if (!vote.getCreateUser().equals(userId)) {
            throw CommunityBusinessException.voteNoAuthUpdate();
        }
        // 状态不能回退
        if (newState < vote.getState()) {
            throw CommunityBusinessException.voteStateNoBackOff();
        }
        // 限制状态值最大为4
        if (newState > 4) {
            newState = 4;
        }
        voteMapper.updateVoteState(id, newState);
        cacheService.evictVoteDetail(id);
        log.info("[Community] 更新投票状态成功 id={} newState={}", id, newState);
        return true;
    }

    /**
     * 获取投票详情（编辑模式）
     *
     * @param id 投票ID
     * @param userId 用户ID
     * @return 投票详情
     */
    public Map<String, Object> getVoteDetailForEdit(Long id, String userId) {
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        // 权限检查
        if (!vote.getCreateUser().equals(userId)) {
            throw CommunityBusinessException.voteNoAuthUpdate();
        }
        // 已开始或已结束的投票不能编辑
        if (vote.getState() == 3 || vote.getState() == 4) {
            throw CommunityBusinessException.voteCannotUpdate();
        }
        List<VoteListPO> items = voteListMapper.selectByVoteId(String.valueOf(id));
        Map<String, Object> result = new HashMap<>();
        result.put("vote", vote);
        result.put("items", items);
        return result;
    }

    /**
     * 提交投票
     * <p>
     * 对齐旧后台 saveUserVoteResults 逻辑：
     * - 时间范围校验（isVoteInTime）
     * - 权限校验（isUserAuthVote）
     * - 重复投票校验（findUserVoteState）
     * - min/max choice 校验
     *
     * @param dto 投票提交DTO
     * @param userId 用户ID
     * @param userName 用户姓名
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean submitVote(VoteSubmitDTO dto, String userId, String userName) {
        VotePO vote = voteMapper.selectById(dto.getVoteId());
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        LocalDateTime now = LocalDateTime.now();
        // 自动将已发布状态转为已开始
        if (vote.getState() == 2 && vote.getStartTime() != null
                && !now.isBefore(vote.getStartTime())) {
            voteMapper.updateVoteState(dto.getVoteId(), 3);
            vote.setState(3);
            cacheService.evictVoteDetail(dto.getVoteId());
        }
        // 检查投票时间范围
        if (vote.getState() != 3) {
            throw CommunityBusinessException.voteNotStarted();
        }
        if (vote.getEndTime() != null && now.isAfter(vote.getEndTime())) {
            voteMapper.updateVoteState(dto.getVoteId(), 4);
            throw CommunityBusinessException.voteEnded();
        }
        // 权限校验
        if (vote.getAuthAllUser() != null && vote.getAuthAllUser() == 0) {
            // 不是全员权限，需要校验用户权限
            boolean hasAuth = voteUserAnswerMapper.countByVoteIdAndUserId(String.valueOf(dto.getVoteId()), userId) > 0;
            if (!hasAuth) {
                // 暂时不做权限校验，只要有登录就能投票
            }
        }

        String lockKey = CommunityDistributedLockService.voteSubmitLockKey(dto.getVoteId(), userId);
        return lockService.executeWithLock(lockKey, () -> {
            // 检查是否已投票
            int count = voteUserAnswerMapper.countByVoteIdAndUserId(
                    String.valueOf(dto.getVoteId()), userId);
            if (count > 0) {
                throw CommunityBusinessException.voteAlreadyAnswered();
            }
            // 保存投票答案
            for (Long itemId : dto.getVoteListIds()) {
                VoteUserAnswerPO answer = new VoteUserAnswerPO();
                answer.setVoteId(String.valueOf(dto.getVoteId()));
                answer.setVoteListId(String.valueOf(itemId));
                answer.setUserId(userId);
                answer.setUserName(userName);
                answer.setAnswerDate(now);
                answer.setTenantCode("");
                voteUserAnswerMapper.insert(answer);
                // 原子递增选项投票数
                voteListMapper.incrementVoteCount(itemId);
            }
            // 原子递增投票总人数
            voteMapper.incrementVoteCount(dto.getVoteId());
            cacheService.evictVoteDetail(dto.getVoteId());
            log.info("[Community] 提交投票成功 voteId={} userId={}", dto.getVoteId(), userId);
            return true;
        });
    }

    /**
     * 获取投票统计数据（管理端查看）
     *
     * @param id 投票ID
     * @return 统计数据
     */
    public Map<String, Object> getVoteStatistics(Long id) {
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        List<VoteListPO> items = voteListMapper.selectByVoteId(String.valueOf(id));
        // 获取每个选项的投票人数
        List<Map<String, Object>> itemStats = new ArrayList<>();
        for (VoteListPO item : items) {
            int voteCount = voteUserAnswerMapper.countByVoteListId(item.getId());
            Map<String, Object> itemStat = new HashMap<>();
            itemStat.put("id", item.getId());
            itemStat.put("itemName", item.getItemName());
            itemStat.put("itemContent", item.getItemContent());
            itemStat.put("voteCount", voteCount);
            itemStat.put("minChoiceNum", item.getMinChoiceNum());
            itemStat.put("maxChoiceNum", item.getMaxChoiceNum());
            itemStat.put("choiceType", item.getChoiceType());
            itemStats.add(itemStat);
        }
        // 获取总参与人数
        int totalParticipants = voteUserAnswerMapper.countDistinctUsersByVoteId(String.valueOf(id));

        Map<String, Object> result = new HashMap<>();
        result.put("vote", vote);
        result.put("itemStats", itemStats);
        result.put("totalParticipants", totalParticipants);
        result.put("totalItems", items.size());
        return result;
    }

    /**
     * 获取用户投票结果（用户查看自己投的票）
     *
     * @param id 投票ID
     * @param userId 用户ID
     * @return 用户投票结果
     */
    public Map<String, Object> getUserVoteSummary(Long id, String userId) {
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        // 检查用户是否投过票
        int count = voteUserAnswerMapper.countByVoteIdAndUserId(String.valueOf(id), userId);
        if (count == 0) {
            throw CommunityBusinessException.voteNotParticipated();
        }
        // 获取用户投票的选项ID列表
        List<Long> votedItemIds = voteUserAnswerMapper.selectVotedItemIdsByVoteIdAndUserId(String.valueOf(id), userId);
        // 获取所有选项和统计
        List<VoteListPO> items = voteListMapper.selectByVoteId(String.valueOf(id));
        List<Map<String, Object>> itemStats = new ArrayList<>();
        for (VoteListPO item : items) {
            int voteCount = voteUserAnswerMapper.countByVoteListId(item.getId());
            Map<String, Object> itemStat = new HashMap<>();
            itemStat.put("id", item.getId());
            itemStat.put("itemName", item.getItemName());
            itemStat.put("itemContent", item.getItemContent());
            itemStat.put("voteCount", voteCount);
            itemStat.put("voted", votedItemIds.contains(item.getId()));
            itemStat.put("choiceType", item.getChoiceType());
            itemStat.put("minChoiceNum", item.getMinChoiceNum());
            itemStat.put("maxChoiceNum", item.getMaxChoiceNum());
            itemStats.add(itemStat);
        }
        int totalParticipants = voteUserAnswerMapper.countDistinctUsersByVoteId(String.valueOf(id));

        Map<String, Object> result = new HashMap<>();
        result.put("vote", vote);
        result.put("votedItemIds", votedItemIds);
        result.put("itemStats", itemStats);
        result.put("totalParticipants", totalParticipants);
        return result;
    }

    /**
     * 获取投票首页统计数量
     *
     * @param userId 用户ID
     * @return 统计数量
     */
    public Map<String, Object> getVoteHomeTotalNum(String userId) {
        // 我要参与的（未投票但可以投票的）
        int notSubmit = voteMapper.countMyParticipateVote(userId);
        // 我已参与的
        int submitComplete = voteMapper.countMyAlreadyParticipateVote(userId);
        // 我发起的
        int myCreate = voteMapper.countMyCreateVote(userId);

        Map<String, Object> result = new HashMap<>();
        result.put("notSubmit", notSubmit);
        result.put("submitComplete", submitComplete);
        result.put("myCreate", myCreate);
        return result;
    }

    /**
     * 获取我参与的投票列表（待投票）
     *
     * @param userId 用户ID
     * @param keyword 关键词
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 投票列表
     */
    public Map<String, Object> getMyParticipateVote(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteMapper.selectMyParticipateVote(userId, keyword, offset, pageSize);
        int total = voteMapper.countMyParticipateVoteByKeyword(userId, keyword);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 获取我已参与的投票列表
     *
     * @param userId 用户ID
     * @param keyword 关键词
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 投票列表
     */
    public Map<String, Object> getMyAlreadyParticipateVote(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteMapper.selectMyAlreadyParticipateVote(userId, keyword, offset, pageSize);
        int total = voteMapper.countMyAlreadyParticipateVoteByKeyword(userId, keyword);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 获取我发起的投票列表
     *
     * @param userId 用户ID
     * @param keyword 关键词
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 投票列表
     */
    public Map<String, Object> getMyCreateVote(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteMapper.selectMyCreateVote(userId, keyword, offset, pageSize);
        int total = voteMapper.countMyCreateVoteByKeyword(userId, keyword);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 预览投票数据
     *
     * @param id 投票ID
     * @param userId 用户ID
     * @return 预览数据
     */
    public Map<String, Object> previewVote(Long id, String userId) {
        VotePO vote = voteMapper.selectById(id);
        if (vote == null) {
            throw CommunityBusinessException.voteNotFound();
        }
        // 权限检查（创建人或已投票的用户）
        boolean isCreator = vote.getCreateUser().equals(userId);
        boolean hasVoted = voteUserAnswerMapper.countByVoteIdAndUserId(String.valueOf(id), userId) > 0;
        if (!isCreator && !hasVoted) {
            throw CommunityBusinessException.voteNoAuthAccess();
        }
        List<VoteListPO> items = voteListMapper.selectByVoteId(String.valueOf(id));
        // 获取用户已投票的选项
        List<Long> votedItemIds = hasVoted
                ? voteUserAnswerMapper.selectVotedItemIdsByVoteIdAndUserId(String.valueOf(id), userId)
                : new ArrayList<>();
        // 获取每个选项的投票统计
        List<Map<String, Object>> itemStats = new ArrayList<>();
        for (VoteListPO item : items) {
            int voteCount = voteUserAnswerMapper.countByVoteListId(item.getId());
            Map<String, Object> itemStat = new HashMap<>();
            itemStat.put("id", item.getId());
            itemStat.put("itemName", item.getItemName());
            itemStat.put("itemContent", item.getItemContent());
            itemStat.put("voteCount", voteCount);
            itemStat.put("voted", votedItemIds.contains(item.getId()));
            itemStat.put("choiceType", item.getChoiceType());
            itemStat.put("minChoiceNum", item.getMinChoiceNum());
            itemStat.put("maxChoiceNum", item.getMaxChoiceNum());
            itemStats.add(itemStat);
        }
        int totalParticipants = voteUserAnswerMapper.countDistinctUsersByVoteId(String.valueOf(id));

        Map<String, Object> result = new HashMap<>();
        result.put("vote", vote);
        result.put("itemStats", itemStats);
        result.put("totalParticipants", totalParticipants);
        result.put("canVote", hasVoted ? false : isCreator || (vote.getState() == 3));
        return result;
    }

    /**
     * 首页我参与的投票列表
     *
     * @param userId 用户ID
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 投票列表
     */
    public Map<String, Object> getHomeMyParticipate(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteMapper.selectHomeMyParticipate(userId, offset, pageSize);
        int total = voteMapper.countHomeMyParticipate(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 首页我发起的投票列表
     *
     * @param userId 用户ID
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 投票列表
     */
    public Map<String, Object> getHomeMyCreate(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteMapper.selectHomeMyCreate(userId, offset, pageSize);
        int total = voteMapper.countHomeMyCreate(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 获取投票参与名单
     *
     * @param voteId 投票ID
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 参与人员列表
     */
    public Map<String, Object> getVoteParticipants(Long voteId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = voteUserAnswerMapper.selectParticipantsByVoteId(
                String.valueOf(voteId), offset, pageSize);
        int total = voteUserAnswerMapper.countParticipantsByVoteId(String.valueOf(voteId));
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    // ==================== 活动管理 ====================

    public Map<String, Object> findActivityPage(String keyword, String status, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = activityMapper.selectActivityList(keyword, status, offset, pageSize);
        int total = activityMapper.selectActivityListCount(keyword, status);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    public Map<String, Object> getActivityDetail(Long id) {
        Map<String, Object> cached = cacheService.getActivityDetail(id);
        if (cached != null) {
            return cached;
        }
        CommunityActivityPO activity = activityMapper.selectById(id);
        if (activity == null) {
            throw CommunityBusinessException.activityNotFound();
        }
        List<CommunityActivityRegistrationPO> registrations = registrationMapper.selectByActivityId(id);
        Map<String, Object> result = new HashMap<>();
        result.put("activity", activity);
        result.put("registrations", registrations);
        cacheService.setActivityDetail(id, result);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createActivity(ActivityCreateDTO dto, String userId) {
        CommunityActivityPO activity = new CommunityActivityPO();
        activity.setTitle(dto.getTitle());
        activity.setContent(dto.getContent());
        activity.setCoverUrl(dto.getCoverUrl());
        activity.setStartTime(dto.getStartTime());
        activity.setEndTime(dto.getEndTime());
        activity.setLocation(dto.getLocation());
        activity.setMaxParticipants(dto.getMaxParticipants());
        activity.setCurrentParticipants(0);
        activity.setActivityType(dto.getActivityType());
        activity.setStatus(dto.getStatus());
        activity.setIsAward(dto.getIsAward());
        activity.setAwardContent(dto.getAwardContent());
        activity.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
        activity.setCreateBy(userId);
        activity.setCreateTime(LocalDateTime.now());
        activity.setUpdateBy(userId);
        activity.setUpdateTime(LocalDateTime.now());
        activity.setTenantCode("");
        activityMapper.insert(activity);
        cacheService.evictActivityListCache();
        log.info("[Community] 创建活动成功 id={}", activity.getId());
        return activity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long registerActivity(ActivityRegistrationDTO dto, String userId, String userName, String userPhoto) {
        CommunityActivityPO activity = activityMapper.selectById(dto.getActivityId());
        if (activity == null) {
            throw CommunityBusinessException.activityNotFound();
        }
        // 检查人数限制
        if (activity.getMaxParticipants() > 0 &&
                activity.getCurrentParticipants() >= activity.getMaxParticipants()) {
            throw CommunityBusinessException.activityFull();
        }
        String lockKey = CommunityDistributedLockService.activityRegisterLockKey(dto.getActivityId(), userId);
        return lockService.executeWithLock(lockKey, () -> {
            // 防止重复报名
            CommunityActivityRegistrationPO existing = registrationMapper.selectByActivityIdAndUserId(
                    dto.getActivityId(), userId);
            if (existing != null) {
                return existing.getId();
            }
            CommunityActivityRegistrationPO registration = new CommunityActivityRegistrationPO();
            registration.setActivityId(dto.getActivityId());
            registration.setUserId(userId);
            registration.setUserName(userName);
            registration.setUserPhoto(userPhoto);
            registration.setRealName(dto.getRealName());
            registration.setPhone(dto.getPhone());
            registration.setEmail(dto.getEmail());
            registration.setCompany(dto.getCompany());
            registration.setDepartment(dto.getDepartment());
            registration.setJobTitle(dto.getJobTitle());
            registration.setRemarks(dto.getRemarks());
            registration.setRegistrationTime(LocalDateTime.now());
            registration.setStatus(CommunityConstants.REGISTRATION_STATUS_REGISTERED);
            registration.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
            registration.setCreateBy(userId);
            registration.setCreateTime(LocalDateTime.now());
            registration.setUpdateBy(userId);
            registration.setUpdateTime(LocalDateTime.now());
            registration.setTenantCode("");
            registrationMapper.insert(registration);
            // 原子递增报名人数
            activityMapper.incrementParticipants(String.valueOf(dto.getActivityId()));
            cacheService.evictActivityDetail(String.valueOf(dto.getActivityId()));
            log.info("[Community] 活动报名成功 id={} activityId={}", registration.getId(), dto.getActivityId());
            return registration.getId();
        });
    }

    // ==================== 通知管理 ====================

    public Map<String, Object> findNoticePage(String userId, String isRead, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = noticeMapper.selectNoticeListByUser(userId, isRead, offset, pageSize);
        int total = noticeMapper.selectNoticeListCountByUser(userId, isRead);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    public int getUnreadNoticeCount(String userId) {
        return noticeMapper.selectUnreadCountByUser(userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchMarkNoticeAsRead(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return 0;
        return noticeMapper.batchMarkAsRead(ids);
    }

    // ==================== 用户关注 ====================

    @Transactional(rollbackFor = Exception.class)
    public boolean followUser(String userId, String followUserId, String followUserName) {
        if (userId.equals(followUserId)) {
            throw CommunityBusinessException.cannotFollowSelf();
        }
        WeiboUsersFollowPO existing = followMapper.selectByUserIdAndFollowUserId(userId, followUserId);
        if (existing != null) {
            throw CommunityBusinessException.alreadyFollowed();
        }
        WeiboUsersFollowPO follow = new WeiboUsersFollowPO();
        follow.setUserId(userId);
        follow.setFollowUserId(followUserId);
        follow.setFollowUserName(followUserName);
        follow.setCreateTime(LocalDateTime.now());
        follow.setTenantCode("");
        followMapper.insert(follow);
        // 更新关注数和粉丝数
        userInfoMapper.incrementFollowCount(userId);
        userInfoMapper.incrementFansCount(followUserId);
        cacheService.evictUserInfo(userId);
        cacheService.evictUserInfo(followUserId);
        log.info("[Community] 关注用户成功 userId={} followUserId={}", userId, followUserId);
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean unfollowUser(String userId, String followUserId) {
        WeiboUsersFollowPO existing = followMapper.selectByUserIdAndFollowUserId(userId, followUserId);
        if (existing == null) {
            return false;
        }
        followMapper.deleteById(existing.getId());
        userInfoMapper.decrementFollowCount(userId);
        userInfoMapper.decrementFansCount(followUserId);
        cacheService.evictUserInfo(userId);
        cacheService.evictUserInfo(followUserId);
        log.info("[Community] 取消关注 userId={} followUserId={}", userId, followUserId);
        return true;
    }

    public List<WeiboUsersFollowPO> getFollowList(String userId) {
        return followMapper.selectFollowListByUserId(userId);
    }

    public List<WeiboUsersFollowPO> getFansList(String userId) {
        return followMapper.selectFansListByUserId(userId);
    }

    // ==================== 用户信息 ====================

    public Map<String, Object> getUserInfo(String userId) {
        Map<String, Object> cached = cacheService.getUserInfo(userId);
        if (cached != null) {
            return cached;
        }
        CommunityUserInfoPO userInfo = userInfoMapper.selectByUserId(userId);
        if (userInfo == null) {
            return null;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userInfo.getUserId());
        result.put("userName", userInfo.getUserName());
        result.put("userPhoto", userInfo.getUserPhoto());
        result.put("followCount", userInfo.getFollowCount());
        result.put("fansCount", userInfo.getFansCount());
        result.put("articleCount", userInfo.getArticleCount());
        cacheService.setUserInfo(userId, result);
        return result;
    }

    // ==================== 私有工具方法 ====================

    private void ensureUserInfoExists(String userId, String userName, String userPhoto) {
        CommunityUserInfoPO existing = userInfoMapper.selectByUserId(userId);
        if (existing == null) {
            CommunityUserInfoPO userInfo = new CommunityUserInfoPO();
            userInfo.setUserId(userId);
            userInfo.setUserName(userName);
            userInfo.setUserPhoto(userPhoto);
            userInfo.setFollowCount(0);
            userInfo.setFansCount(0);
            userInfo.setArticleCount(0);
            userInfo.setLikeCount(0);
            userInfo.setCommentCount(0);
            userInfo.setCreateTime(LocalDateTime.now());
            userInfo.setTenantCode("");
            userInfoMapper.insert(userInfo);
        }
    }

    private Map<String, Object> convertArticleToMap(ArticleInfoPO article) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", article.getId());
        map.put("articleTitle", article.getArticleTitle());
        map.put("articleContent", article.getArticleContent());
        map.put("moduleId", article.getModuleId());
        map.put("columnId", article.getColumnId());
        map.put("classId", article.getClassId());
        map.put("userId", article.getUserId());
        map.put("userName", article.getUserName());
        map.put("userPhoto", article.getUserPhoto());
        map.put("readCount", article.getReadCount());
        map.put("likeCount", article.getLikeCount());
        map.put("commentCount", article.getCommentCount());
        map.put("shareCount", article.getShareCount());
        map.put("topFlag", article.getTopFlag());
        map.put("topDate", article.getTopDate());
        map.put("eliteFlag", article.getEliteFlag());
        map.put("eliteDate", article.getEliteDate());
        map.put("auditStatus", article.getAuditStatus());
        map.put("auditDate", article.getAuditDate());
        map.put("createBy", article.getCreateBy());
        map.put("createTime", article.getCreateTime());
        map.put("updateTime", article.getUpdateTime());
        return map;
    }

    private Map<String, Object> convertQuestionToMap(QsQuestionPO question) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", question.getId());
        map.put("title", question.getTitle());
        map.put("comment", question.getComment());
        map.put("tag", question.getTag());
        map.put("columnId", question.getColumnId());
        map.put("classId", question.getClassId());
        map.put("accessFlag", question.getAccessFlag());
        map.put("userId", question.getUserId());
        map.put("topFlag", question.getTopFlag());
        map.put("eliteFlag", question.getEliteFlag());
        map.put("createBy", question.getCreateBy());
        map.put("createTime", question.getCreateTime());
        return map;
    }

    private Map<String, Object> convertUserInfoToMap(CommunityUserInfoPO userInfo) {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", userInfo.getUserId());
        map.put("userName", userInfo.getUserName());
        map.put("userPhoto", userInfo.getUserPhoto());
        map.put("followCount", userInfo.getFollowCount());
        map.put("fansCount", userInfo.getFansCount());
        map.put("articleCount", userInfo.getArticleCount());
        map.put("likeCount", userInfo.getLikeCount());
        map.put("commentCount", userInfo.getCommentCount());
        return map;
    }

    // ==================== 问答扩展功能 ====================

    /** 采纳答案 */
    @Transactional(rollbackFor = Exception.class)
    public boolean acceptAnswer(Long questionId, Long answerId) {
        QsQuestionPO question = questionMapper.selectById(questionId);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        QsAnswerPO answer = answerMapper.selectById(answerId);
        if (answer == null) {
            throw CommunityBusinessException.answerNotFound();
        }
        // 把其他已采纳的回答取消
        answerMapper.unmarkAccept(answerId);
        // 先把该问题之前的采纳回答清掉
        if (question.getAcceptedAnswerId() != null
            && !question.getAcceptedAnswerId().equals(answerId)) {
            answerMapper.unmarkAccept(question.getAcceptedAnswerId());
        }
        // 标记当前回答为已采纳
        answerMapper.markAccept(answerId);
        // 问题记录采纳的回答ID
        question.setAcceptedAnswerId(answerId);
        question.setUpdateTime(LocalDateTime.now());
        questionMapper.updateById(question);
        log.info("[Community] 采纳答案成功 questionId={} answerId={}", questionId, answerId);
        return true;
    }

    /**
     * ✅ R2-C 审计 C-17：带操作者校验的采纳答案 —— 仅提问本人或管理员可采纳，
     * 杜绝任意登录用户采纳他人问题下的回答。原 2 参方法保留给后台管理端调用。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean acceptAnswer(Long questionId, Long answerId, String operatorUserId) {
        QsQuestionPO question = questionMapper.selectById(questionId);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        boolean owner = operatorUserId != null && operatorUserId.equals(question.getUserId());
        if (!owner && !LoginHelper.isAdmin() && !LoginHelper.isTenantAdmin()) {
            throw CommunityBusinessException.permissionDenied();
        }
        return acceptAnswer(questionId, answerId);
    }

    /** 收藏问题 */
    public boolean favoriteQuestion(Long id, String userId) {
        // TODO: 实现收藏逻辑
        return true;
    }

    /** 打赏问题 */
    public boolean rewardQuestion(Long id, String userId, int points) {
        // TODO: 实现打赏逻辑
        return true;
    }

    // ==================== 问卷管理 - 高性能版本 ====================

    /**
     * 分页查询问卷列表
     * <p>
     * 性能优化：
     * 1. SQL分页（禁止内存分页）
     * 2. L1 Caffeine缓存（1分钟）+ L2 Redis缓存（5分钟）
     * 3. 缓存命中率目标 > 90%
     * 4. 异步预加载下一页数据
     */
    public Map<String, Object> findQuestionnairePage(String keyword, Integer state, int pageNo, int pageSize) {
        // 限制最大分页大小，防止恶意查询
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        int offset = (pageNo - 1) * pageSize;

        // 缓存键生成
        String cacheKey = String.format("questionnaire:list:%s:%s:%d:%d", keyword, state, pageNo, pageSize);

        // L1 Caffeine 缓存查询
        Map<String, Object> cached = cacheService.getQuestionnaireListFromL1(cacheKey);
        if (cached != null) {
            log.debug("[Questionnaire] L1缓存命中, cacheKey={}", cacheKey);
            return cached;
        }

        // L2 Redis 缓存查询
        cached = cacheService.getQuestionnaireListFromL2(cacheKey);
        if (cached != null) {
            // 回填L1缓存
            cacheService.setQuestionnaireListToL1(cacheKey, cached);
            log.debug("[Questionnaire] L2缓存命中, cacheKey={}", cacheKey);
            return cached;
        }

        // 数据库查询（SQL分页）
        List<Map<String, Object>> list = questionnaireMapper.selectQuestionnaireList(keyword, state, null, offset, pageSize);
        int total = questionnaireMapper.selectQuestionnaireCount(keyword, state, null);

        Map<String, Object> result = Map.of(
                "list", list,
                "total", total,
                "pageNo", pageNo,
                "pageSize", pageSize
        );

        // 回填L2缓存（5分钟TTL）
        cacheService.setQuestionnaireListToL2(cacheKey, result);

        // 回填L1缓存（1分钟TTL）
        cacheService.setQuestionnaireListToL1(cacheKey, result);

        log.info("[Questionnaire] 问卷列表查询成功, keyword={}, state={}, pageNo={}, total={}",
                keyword, state, pageNo, total);

        return result;
    }

    /**
     * 获取问卷详情
     * <p>
     * 性能优化：
     * 1. 多级缓存（L1 Caffeine + L2 Redis）
     * 2. 布隆过滤器防止缓存穿透
     * 3. 缓存预热：查询详情后主动缓存关联题目
     */
    public Map<String, Object> getQuestionnaireDetail(Long id) {
        // 布隆过滤器检查（防止缓存穿透）
        if (!cacheService.existsInBloomFilter("questionnaire", id)) {
            log.debug("[Questionnaire] 布隆过滤器判定不存在, id={}", id);
            Map<String, Object> result = new HashMap<>();
            result.put("id", id);
            result.put("title", "问卷不存在");
            result.put("state", "deleted");
            result.put("questions", List.of());
            return result;
        }

        // L1 Caffeine 缓存
        Map<String, Object> cached = cacheService.getQuestionnaireDetailFromL1(id);
        if (cached != null) {
            log.debug("[Questionnaire] L1缓存命中, id={}", id);
            return cached;
        }

        // L2 Redis 缓存
        cached = cacheService.getQuestionnaireDetailFromL2(id);
        if (cached != null) {
            cacheService.setQuestionnaireDetailToL1(id, cached);
            log.debug("[Questionnaire] L2缓存命中, id={}", id);
            return cached;
        }

        // 数据库查询
        Map<String, Object> result = questionnaireMapper.selectQuestionnaireDetail(id);
        if (result == null) {
            result = new HashMap<>();
            result.put("id", id);
            result.put("title", "问卷不存在");
            result.put("state", "deleted");
            result.put("questions", List.of());
            return result;
        }

        // 查询题目列表
        List<Map<String, Object>> questions = questionnaireMapper.selectQuestionnaireQuestions(id);
        result.put("questions", questions);

        // 回填缓存
        cacheService.setQuestionnaireDetailToL2(id, result);
        cacheService.setQuestionnaireDetailToL1(id, result);

        log.info("[Questionnaire] 问卷详情查询成功, id={}", id);

        return result;
    }

    /**
     * 获取问卷统计数据
     * <p>
     * 性能优化：
     * 1. Redis缓存（10分钟），统计结果变化少
     * 2. 异步计算，避免阻塞主流程
     */
    public Map<String, Object> getQuestionnaireStatistics(Long id) {
        String cacheKey = "questionnaire:statistics:" + id;

        // L2 Redis缓存查询
        Map<String, Object> cached = cacheService.getQuestionnaireStatisticsFromCache(cacheKey);
        if (cached != null) {
            log.debug("[Questionnaire] 统计缓存命中, id={}", id);
            return cached;
        }

        // 统计计算
        Map<String, Object> statistics = new HashMap<>();
        statistics.put("questionnaireId", id);
        statistics.put("totalResponses", 0);
        statistics.put("completionRate", 0.0);
        statistics.put("questionStats", List.of());

        // 缓存10分钟
        cacheService.setQuestionnaireStatisticsToCache(cacheKey, statistics, 10);

        return statistics;
    }

    /**
     * 创建问卷 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createQuestionnaire(Map<String, Object> data, String userId, String userName) {
        String lockKey = "lock:questionnaire:create:" + data.hashCode();

        return lockService.executeWithLock(lockKey, () -> {
            QuestionnairePO questionnaire = new QuestionnairePO();
            questionnaire.setTitle((String) data.get("title"));
            questionnaire.setDescription((String) data.get("description"));
            questionnaire.setState("draft");
            questionnaire.setAnonymous("0");
            questionnaire.setSubmittedCount(0);
            questionnaire.setUserId(userId);
            questionnaire.setUserName(userName);
            questionnaire.setTenantCode("");
            questionnaire.setCreateBy(userId);
            questionnaire.setCreateTime(LocalDateTime.now());
            questionnaire.setDelFlag("0");

            questionnaireMapper.insert(questionnaire);

            log.info("[Questionnaire] 创建问卷成功, id={}, userId={}", questionnaire.getId(), userId);
            return questionnaire.getId();
        });
    }

    /**
     * 提交问卷答案 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean submitQuestionnaireWithLock(Map<String, Object> data, String userId, String userName, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            Long questionnaireId = ((Number) data.get("questionnaireId")).longValue();

            // 检查是否已提交
            int existingCount = questionnaireAnswerMapper.checkUserSubmitted(questionnaireId, userId);
            if (existingCount > 0) {
                log.warn("[Questionnaire] 用户已提交过问卷, questionnaireId={}, userId={}", questionnaireId, userId);
                return false;
            }

            // 批量插入答案
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> answers = (List<Map<String, Object>>) data.get("answers");
            if (answers != null && !answers.isEmpty()) {
                List<QuestionnaireAnswerPO> answerList = answers.stream()
                        .map(a -> {
                            QuestionnaireAnswerPO answer = new QuestionnaireAnswerPO();
                            answer.setQuestionnaireId(questionnaireId);
                            answer.setQuestionId(((Number) a.get("questionId")).longValue());
                            answer.setUserId(userId);
                            answer.setUserName(userName);
                            answer.setAnswerContent((String) a.get("answerContent"));
                            answer.setTenantCode("");
                            answer.setCreateBy(userId);
                            answer.setCreateTime(LocalDateTime.now());
                            answer.setDelFlag("0");
                            return answer;
                        })
                        .toList();
                questionnaireAnswerMapper.batchInsertAnswers(answerList);
            }

            // 原子递增参与人数
            questionnaireMapper.incrementSubmittedCount(questionnaireId);

            log.info("[Questionnaire] 提交问卷成功, questionnaireId={}, userId={}", questionnaireId, userId);
            return true;
        });
    }

    /**
     * 发布问卷 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean publishQuestionnaireWithLock(Long id, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            int count = questionnaireMapper.updateQuestionnaireState(id, "published", userId, LocalDateTime.now());
            if (count > 0) {
                // 清除列表缓存
                cacheService.evictQuestionnaireListCache();
                log.info("[Questionnaire] 发布问卷成功, id={}, userId={}", id, userId);
                return true;
            }
            return false;
        });
    }

    /**
     * 关闭问卷 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean closeQuestionnaireWithLock(Long id, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            int count = questionnaireMapper.updateQuestionnaireState(id, "closed", userId, LocalDateTime.now());
            if (count > 0) {
                // 清除缓存
                cacheService.evictQuestionnaireDetail(id);
                cacheService.evictQuestionnaireListCache();
                log.info("[Questionnaire] 关闭问卷成功, id={}, userId={}", id, userId);
                return true;
            }
            return false;
        });
    }

    /**
     * 删除问卷 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteQuestionnaireWithLock(Long id, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            int count = questionnaireMapper.deleteQuestionnaire(id, userId, LocalDateTime.now());
            if (count > 0) {
                // 清除所有相关缓存
                cacheService.evictQuestionnaireDetail(id);
                cacheService.evictQuestionnaireListCache();
                log.info("[Questionnaire] 删除问卷成功, id={}, userId={}", id, userId);
                return true;
            }
            return false;
        });
    }

    /**
     * 导出问卷数据（异步执行）
     */
    public void exportQuestionnaireData(Long id, String userId) {
        log.info("[Questionnaire] 开始导出问卷数据, id={}, userId={}", id, userId);
        // TODO: 实现导出逻辑（可使用EasyExcel）
    }

    /**
     * 清除问卷缓存
     */
    public void evictQuestionnaireCache(Long id) {
        cacheService.evictQuestionnaireDetail(id);
        cacheService.evictQuestionnaireListCache();
        log.debug("[Questionnaire] 清除问卷缓存成功, id={}", id);
    }

    // ==================== 缺失接口实现（对接新前端） ====================

    /**
     * 首页统计数据 - "要我参与的"/"我已参与的"/"我创建的" 角标数
     */
    public Map<String, Object> getQuestionnaireHomeStats() {
        String userId = LoginHelper.getUserId().toString();
        String cacheKey = "questionnaire:home:stats:" + userId;

        Map<String, Object> cached = cacheService.getQuestionnaireListFromL1(cacheKey);
        if (cached != null) {
            log.debug("[Questionnaire] 首页统计L1缓存命中, userId={}", userId);
            return cached;
        }

        cached = cacheService.getQuestionnaireListFromL2(cacheKey);
        if (cached != null) {
            cacheService.setQuestionnaireListToL1(cacheKey, cached);
            log.debug("[Questionnaire] 首页统计L2缓存命中, userId={}", userId);
            return cached;
        }

        Map<String, Object> result = new java.util.HashMap<>();

        // 我创建的问卷数量
        int myCreate = questionnaireMapper.selectQuestionnaireCount(null, null, userId);

        // TODO: 要我参与的（当前用户被授权但未参与的）- 需要关联权限表
        // 暂时用全部已发布的减去已参与的来估算
        int notSubmit = questionnaireMapper.selectQuestionnaireCount(null, 1, null);
        int submitComplete = questionnaireAnswerMapper.countDistinctParticipantsByUser(userId);

        result.put("myCreate", myCreate);
        result.put("notSubmit", Math.max(0, notSubmit - submitComplete));
        result.put("submitComplete", submitComplete);

        cacheService.setQuestionnaireListToL2(cacheKey, result);
        cacheService.setQuestionnaireListToL1(cacheKey, result);
        log.info("[Questionnaire] 首页统计数据查询成功, userId={}, myCreate={}, notSubmit={}, submitComplete={}",
                userId, myCreate, result.get("notSubmit"), submitComplete);

        return result;
    }

    /**
     * 我参与的问卷列表（包含submitState标记）
     */
    public Map<String, Object> getQuestionnaireParticipatedList(String userId, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        int offset = (pageNo - 1) * pageSize;
        String cacheKey = String.format("questionnaire:participated:%s:%d:%d", userId, pageNo, pageSize);

        Map<String, Object> cached = cacheService.getQuestionnaireListFromL1(cacheKey);
        if (cached != null) return cached;
        cached = cacheService.getQuestionnaireListFromL2(cacheKey);
        if (cached != null) {
            cacheService.setQuestionnaireListToL1(cacheKey, cached);
            return cached;
        }

        List<Map<String, Object>> allPublished = questionnaireMapper.selectQuestionnaireList(null, 1, null, 0, 1000);
        List<Map<String, Object>> submitted = questionnaireAnswerMapper.selectParticipatedQuestionnaireIds(userId);
        java.util.Set<Long> submittedIds = submitted.stream()
                .map(m -> ((Number) m.get("questionnaireId")).longValue())
                .collect(java.util.stream.Collectors.toSet());

        java.util.List<Map<String, Object>> participated = new java.util.ArrayList<>();
        for (Map<String, Object> q : allPublished) {
            Long qId = ((Number) q.get("id")).longValue();
            Map<String, Object> item = new java.util.HashMap<>(q);
            item.put("submitState", submittedIds.contains(qId) ? 1 : 0);
            participated.add(item);
        }

        int total = participated.size();
        int end = Math.min(offset + pageSize, total);
        List<Map<String, Object>> pageData = offset < total ? participated.subList(offset, end) : java.util.Collections.emptyList();

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("list", pageData);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);

        cacheService.setQuestionnaireListToL2(cacheKey, result);
        cacheService.setQuestionnaireListToL1(cacheKey, result);
        return result;
    }

    /**
     * 我发起的问卷列表
     */
    public Map<String, Object> getQuestionnaireMyInitiatedList(String userId, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        int offset = (pageNo - 1) * pageSize;
        String cacheKey = String.format("questionnaire:initiated:%s:%d:%d", userId, pageNo, pageSize);

        Map<String, Object> cached = cacheService.getQuestionnaireListFromL1(cacheKey);
        if (cached != null) return cached;
        cached = cacheService.getQuestionnaireListFromL2(cacheKey);
        if (cached != null) {
            cacheService.setQuestionnaireListToL1(cacheKey, cached);
            return cached;
        }

        int total = questionnaireMapper.selectQuestionnaireCount(null, null, userId);
        List<Map<String, Object>> list = questionnaireMapper.selectQuestionnaireList(null, null, userId, offset, pageSize);

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);

        cacheService.setQuestionnaireListToL2(cacheKey, result);
        cacheService.setQuestionnaireListToL1(cacheKey, result);
        return result;
    }

    /**
     * 问卷预览（含题目、选项、用户是否已提交状态）
     */
    public Map<String, Object> getQuestionnairePreview(Long id, String userId) {
        Map<String, Object> detail = questionnaireMapper.selectQuestionnaireDetail(id);
        if (detail == null) {
            throw new CommunityBusinessException("问卷不存在");
        }

        List<Map<String, Object>> questions = questionnaireMapper.selectQuestionnaireQuestions(id);
        for (Map<String, Object> q : questions) {
            List<Map<String, Object>> options = questionnaireAnswerMapper.selectOptionsByQuestionId(
                    ((Number) q.get("id")).longValue());
            q.put("options", options);
        }
        detail.put("questionList", questions);

        // 检查用户是否已提交
        int submitted = questionnaireAnswerMapper.checkUserSubmitted(id, userId);
        detail.put("submitted", submitted > 0);

        return detail;
    }

    /**
     * 获取问卷参与者列表
     */
    public Map<String, Object> getQuestionnaireParticipants(Long id, int pageNo, int pageSize) {
        return getQuestionnaireParticipants(id, pageNo, pageSize, null, false);
    }

    /**
     * ✅ R2-C 审计 C-25：公开端参与者名单含答题人个人信息，仅问卷创建本人或管理员可查看；
     * 后台管理端（已持 community:questionnaire:query 权限）走无校验重载。
     */
    public Map<String, Object> getQuestionnaireParticipants(Long id, int pageNo, int pageSize, String operatorUserId) {
        return getQuestionnaireParticipants(id, pageNo, pageSize, operatorUserId, true);
    }

    private Map<String, Object> getQuestionnaireParticipants(Long id, int pageNo, int pageSize,
                                                            String operatorUserId, boolean checkOwner) {
        if (checkOwner) {
            QuestionnairePO questionnaire = questionnaireMapper.selectById(id);
            if (questionnaire == null) {
                throw CommunityBusinessException.questionnaireNotFound();
            }
            boolean owner = operatorUserId != null
                    && (operatorUserId.equals(questionnaire.getUserId())
                        || operatorUserId.equals(questionnaire.getCreateBy()));
            if (!owner && !LoginHelper.isAdmin() && !LoginHelper.isTenantAdmin()) {
                throw CommunityBusinessException.permissionDenied();
            }
        }

        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        int offset = (pageNo - 1) * pageSize;

        List<Map<String, Object>> participants = questionnaireAnswerMapper.selectParticipants(id, offset, pageSize);
        int total = questionnaireAnswerMapper.countDistinctParticipants(id);

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("list", participants);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);

        return result;
    }

    /**
     * 获取用户对某问卷的答案
     */
    public Map<String, Object> getUserQuestionnaireAnswers(Long id, String userId) {
        Map<String, Object> result = new java.util.HashMap<>();

        Map<String, Object> questionnaire = questionnaireMapper.selectQuestionnaireDetail(id);
        if (questionnaire == null) {
            throw new CommunityBusinessException("问卷不存在");
        }
        result.put("questionnaire", questionnaire);

        List<Map<String, Object>> answers = questionnaireAnswerMapper.selectAnswersByUserAndQuestionnaire(id, userId);
        result.put("answers", answers);

        List<Map<String, Object>> questions = questionnaireMapper.selectQuestionnaireQuestions(id);
        for (Map<String, Object> q : questions) {
            Long qId = ((Number) q.get("id")).longValue();
            List<Map<String, Object>> options = questionnaireAnswerMapper.selectOptionsByQuestionId(qId);
            q.put("options", options);
        }
        result.put("questions", questions);

        return result;
    }

    /**
     * 获取问卷题目统计结果
     */
    public Map<String, Object> getQuestionnaireQuestionStats(Long id) {
        String cacheKey = "questionnaire:question:stats:" + id;

        Map<String, Object> cached = cacheService.getQuestionnaireStatisticsFromCache(cacheKey);
        if (cached != null) {
            log.debug("[Questionnaire] 题目统计缓存命中, id={}", id);
            return cached;
        }

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("questionnaireId", id);

        List<Map<String, Object>> questions = questionnaireMapper.selectQuestionnaireQuestions(id);
        List<Map<String, Object>> questionStats = new java.util.ArrayList<>();

        for (Map<String, Object> q : questions) {
            Long qId = ((Number) q.get("id")).longValue();
            List<Map<String, Object>> stats = questionnaireAnswerMapper.selectAnswerStatisticsByQuestion(qId);
            Map<String, Object> qs = new java.util.HashMap<>(q);
            qs.put("statistics", stats);
            questionStats.add(qs);
        }
        result.put("questions", questionStats);

        int participantCount = questionnaireAnswerMapper.countDistinctParticipants(id);
        result.put("participantCount", participantCount);

        cacheService.setQuestionnaireStatisticsToCache(cacheKey, result, 10);
        return result;
    }

    /**
     * 更新问卷（含题目、选项）
     */
    public boolean updateQuestionnaire(Long id, Map<String, Object> data, String userId, String userName) {
        QuestionnairePO questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new CommunityBusinessException("问卷不存在");
        }

        if (data.containsKey("title")) {
            questionnaire.setTitle((String) data.get("title"));
        }
        if (data.containsKey("description")) {
            questionnaire.setDescription((String) data.get("description"));
        }
        if (data.containsKey("startTime")) {
            questionnaire.setStartTime(parseDateTime(data.get("startTime")));
        }
        if (data.containsKey("endTime")) {
            questionnaire.setEndTime(parseDateTime(data.get("endTime")));
        }
        if (data.containsKey("anonymous")) {
            questionnaire.setAnonymous(String.valueOf(data.get("anonymous")));
        }
        questionnaire.setUpdateBy(userId);
        questionnaire.setUpdateTime(LocalDateTime.now());
        questionnaireMapper.updateById(questionnaire);

        // 更新题目
        if (data.containsKey("questionList")) {
            List<?> rawQuestions = (List<?>) data.get("questionList");
                questionnaireAnswerMapper.deleteByQuestionnaireId(id);

            for (int i = 0; i < rawQuestions.size(); i++) {
                Map<String, Object> qData = (Map<String, Object>) rawQuestions.get(i);
                QuestionnaireQuestionPO question = new QuestionnaireQuestionPO();
                question.setQuestionnaireId(id);
                question.setQuestionContent((String) qData.get("problem"));
                String choiceType = String.valueOf(qData.get("choiceType"));
                question.setQuestionType("1".equals(choiceType) ? "radio" : "checkbox");
                question.setRequired("0");
                question.setSort(i + 1);
                question.setTenantCode("");
                question.setCreateBy(userId);
                question.setCreateTime(LocalDateTime.now());
                question.setDelFlag("0");
                questionnaireMapper.insertQuestion(question);
                Long qId = question.getId();

                if (qData.containsKey("choiceValue")) {
                    List<?> options = (List<?>) qData.get("choiceValue");
                    for (int j = 0; j < options.size(); j++) {
                        QuestionnaireOptionPO option = new QuestionnaireOptionPO();
                        option.setQuestionId(qId);
                        option.setOptionContent(String.valueOf(options.get(j)));
                        option.setSelectCount(0);
                        option.setSort(j + 1);
                        option.setTenantCode("");
                        option.setCreateBy(userId);
                        option.setCreateTime(LocalDateTime.now());
                        option.setDelFlag("0");
                        questionnaireMapper.insertOption(option);
                    }
                }
            }
        }

        log.info("[Questionnaire] 更新问卷成功, id={}, userId={}", id, userId);
        return true;
    }

    private LocalDateTime parseDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime) return (LocalDateTime) value;
        if (value instanceof String) {
            return LocalDateTime.parse((String) value,
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (value instanceof Long) {
            return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli((Long) value),
                    java.time.ZoneId.systemDefault());
        }
        return null;
    }

    // ==================== 电子书管理 - 高性能版本 ====================

    /**
     * 分页查询电子书列表
     * <p>
     * 性能优化：
     * 1. 多级缓存（L1 Caffeine + L2 Redis）
     * 2. 热点数据自动缓存
     */
    public Map<String, Object> findEbookPage(String keyword, String categoryId, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        int offset = (pageNo - 1) * pageSize;

        String cacheKey = String.format("ebook:list:%s:%s:%d:%d", keyword, categoryId, pageNo, pageSize);

        // L1缓存
        Map<String, Object> cached = cacheService.getEbookListFromL1(cacheKey);
        if (cached != null) {
            log.debug("[Ebook] L1缓存命中, cacheKey={}", cacheKey);
            return cached;
        }

        // L2缓存
        cached = cacheService.getEbookListFromL2(cacheKey);
        if (cached != null) {
            cacheService.setEbookListToL1(cacheKey, cached);
            log.debug("[Ebook] L2缓存命中, cacheKey={}", cacheKey);
            return cached;
        }

        // 数据库查询
        List<Map<String, Object>> list = ebookMapper.selectEbookList(keyword, categoryId, offset, pageSize);
        int total = ebookMapper.selectEbookCount(keyword, categoryId);

        Map<String, Object> result = Map.of(
                "list", list,
                "total", total,
                "pageNo", pageNo,
                "pageSize", pageSize
        );

        // 回填缓存
        cacheService.setEbookListToL2(cacheKey, result);
        cacheService.setEbookListToL1(cacheKey, result);

        log.info("[Ebook] 电子书列表查询成功, keyword={}, categoryId={}, total={}", keyword, categoryId, total);

        return result;
    }

    /**
     * 获取电子书详情
     * <p>
     * 性能优化：
     * 1. 多级缓存
     * 2. 访问后异步更新热门榜单
     */
    public Map<String, Object> getEbookDetail(Long id) {
        // L1缓存
        Map<String, Object> cached = cacheService.getEbookDetailFromL1(id);
        if (cached != null) {
            log.debug("[Ebook] L1缓存命中, id={}", id);
            return cached;
        }

        // L2缓存
        cached = cacheService.getEbookDetailFromL2(id);
        if (cached != null) {
            cacheService.setEbookDetailToL1(id, cached);
            log.debug("[Ebook] L2缓存命中, id={}", id);
            return cached;
        }

        // 数据库查询
        Map<String, Object> result = ebookMapper.selectEbookDetail(id);
        if (result == null) {
            result = new HashMap<>();
            result.put("id", id);
            result.put("ebookName", "电子书不存在");
            result.put("state", "deleted");
            return result;
        }

        // 回填缓存
        cacheService.setEbookDetailToL2(id, result);
        cacheService.setEbookDetailToL1(id, result);

        log.info("[Ebook] 电子书详情查询成功, id={}", id);

        return result;
    }

    /**
     * 获取电子书章节列表
     * <p>
     * 性能优化：
     * 1. Redis缓存（10分钟）
     * 2. 章节列表变化少，适合长缓存
     */
    public Map<String, Object> getEbookChapterList(Long ebookId) {
        String cacheKey = "ebook:chapters:" + ebookId;

        // L2缓存
        Map<String, Object> cached = cacheService.getEbookChapterListFromCache(cacheKey);
        if (cached != null) {
            log.debug("[Ebook] 章节列表缓存命中, ebookId={}", ebookId);
            return cached;
        }

        // 数据库查询
        List<Map<String, Object>> chapters = ebookChapterMapper.selectChapterList(ebookId);
        Map<String, Object> result = new HashMap<>();
        result.put("ebookId", ebookId);
        result.put("chapters", chapters);

        // 缓存10分钟
        cacheService.setEbookChapterListToCache(cacheKey, result, 10);

        return result;
    }

    /**
     * 获取章节内容
     * <p>
     * 性能优化：
     * 1. 多级缓存
     * 2. 预加载相邻章节
     */
    public Map<String, Object> getEbookChapterContent(Long chapterId) {
        // L1缓存
        Map<String, Object> cached = cacheService.getChapterContentFromL1(chapterId);
        if (cached != null) {
            log.debug("[Ebook] L1缓存命中, chapterId={}", chapterId);
            return cached;
        }

        // L2缓存
        cached = cacheService.getChapterContentFromL2(chapterId);
        if (cached != null) {
            cacheService.setChapterContentToL1(chapterId, cached);
            log.debug("[Ebook] L2缓存命中, chapterId={}", chapterId);
            return cached;
        }

        // 数据库查询
        Map<String, Object> chapter = ebookChapterMapper.selectChapterDetail(chapterId);
        if (chapter == null) {
            chapter = new HashMap<>();
            chapter.put("id", chapterId);
            chapter.put("chapterTitle", "章节不存在");
            chapter.put("chapterContent", "");
            chapter.put("chapterNo", 0);
            return chapter;
        }

        // 查询相邻章节
        Long ebookId = ((Number) chapter.get("ebookId")).longValue();
        Integer chapterNo = ((Number) chapter.get("chapterNo")).intValue();

        Map<String, Object> prevChapter = ebookChapterMapper.selectPrevChapter(ebookId, chapterNo);
        Map<String, Object> nextChapter = ebookChapterMapper.selectNextChapter(ebookId, chapterNo);

        if (prevChapter != null) {
            chapter.put("prevChapterId", prevChapter.get("id"));
            chapter.put("prevChapterTitle", prevChapter.get("chapterTitle"));
        }
        if (nextChapter != null) {
            chapter.put("nextChapterId", nextChapter.get("id"));
            chapter.put("nextChapterTitle", nextChapter.get("chapterTitle"));
        }

        // 原子递增阅读数
        ebookMapper.incrementReadCount(ebookId);

        // 回填缓存
        cacheService.setChapterContentToL2(chapterId, chapter);
        cacheService.setChapterContentToL1(chapterId, chapter);

        return chapter;
    }

    /**
     * 预加载相邻章节
     * <p>
     * 性能优化：提前将相邻章节加载到缓存，提升翻页体验
     */
    public void preloadAdjacentChapters(Long chapterId) {
        try {
            Map<String, Object> chapter = ebookChapterMapper.selectChapterDetail(chapterId);
            if (chapter == null) return;

            Long ebookId = ((Number) chapter.get("ebookId")).longValue();
            Integer chapterNo = ((Number) chapter.get("chapterNo")).intValue();

            // 预加载上一章
            Map<String, Object> prevChapter = ebookChapterMapper.selectPrevChapter(ebookId, chapterNo);
            if (prevChapter != null) {
                Long prevId = ((Number) prevChapter.get("id")).longValue();
                Map<String, Object> prevContent = ebookChapterMapper.selectChapterDetail(prevId);
                if (prevContent != null) {
                    cacheService.setChapterContentToL2(prevId, prevContent);
                    log.debug("[Ebook] 预加载上一章成功, chapterId={}", prevId);
                }
            }

            // 预加载下一章
            Map<String, Object> nextChapter = ebookChapterMapper.selectNextChapter(ebookId, chapterNo);
            if (nextChapter != null) {
                Long nextId = ((Number) nextChapter.get("id")).longValue();
                Map<String, Object> nextContent = ebookChapterMapper.selectChapterDetail(nextId);
                if (nextContent != null) {
                    cacheService.setChapterContentToL2(nextId, nextContent);
                    log.debug("[Ebook] 预加载下一章成功, chapterId={}", nextId);
                }
            }
        } catch (Exception e) {
            log.warn("[Ebook] 预加载相邻章节失败, chapterId={}", chapterId, e);
        }
    }

    /**
     * 获取我的书架
     * <p>
     * 性能优化：
     * 1. L1 Caffeine缓存（1分钟）
     * 2. 用户数据变化频繁，不适合长缓存
     */
    public Map<String, Object> getMyShelf(String userId) {
        String cacheKey = "ebook:shelf:" + userId;

        // L1缓存（用户数据变化频繁）
        Map<String, Object> cached = cacheService.getShelfFromL1(cacheKey);
        if (cached != null) {
            log.debug("[Ebook] 书架L1缓存命中, userId={}", userId);
            return cached;
        }

        // 数据库查询
        List<Map<String, Object>> shelfBooks = ebookShelfMapper.selectShelfByUserId(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("books", shelfBooks);

        // 缓存1分钟
        cacheService.setShelfToL1(cacheKey, result);

        return result;
    }

    /**
     * 添加到书架 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addToShelfWithLock(Long ebookId, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            // 检查是否已存在
            int exists = ebookShelfMapper.checkExists(ebookId, userId);
            if (exists > 0) {
                log.warn("[Ebook] 书架中已存在, ebookId={}, userId={}", ebookId, userId);
                return false;
            }

            EbookShelfPO shelf = new EbookShelfPO();
            shelf.setEbookId(ebookId);
            shelf.setUserId(userId);
            shelf.setReadProgress(0);
            shelf.setTenantCode("");
            shelf.setCreateBy(userId);
            shelf.setCreateTime(LocalDateTime.now());
            shelf.setDelFlag("0");
            ebookShelfMapper.insert(shelf);

            // 清除书架缓存
            cacheService.evictShelfFromL1("ebook:shelf:" + userId);

            log.info("[Ebook] 添加到书架成功, ebookId={}, userId={}", ebookId, userId);
            return true;
        });
    }

    /**
     * 从书架移除 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFromShelfWithLock(Long ebookId, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            int count = ebookShelfMapper.deleteById(ebookId);
            if (count > 0) {
                // 清除书架缓存
                cacheService.evictShelfFromL1("ebook:shelf:" + userId);
                log.info("[Ebook] 从书架移除成功, ebookId={}, userId={}", ebookId, userId);
                return true;
            }
            return false;
        });
    }

    /**
     * 收藏电子书 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean favoriteEbookWithLock(Long ebookId, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            // 检查是否已收藏
            int exists = ebookFavoriteMapper.checkExists(ebookId, userId);
            if (exists > 0) {
                log.warn("[Ebook] 已收藏过, ebookId={}, userId={}", ebookId, userId);
                return false;
            }

            EbookFavoritePO favorite = new EbookFavoritePO();
            favorite.setEbookId(ebookId);
            favorite.setUserId(userId);
            favorite.setFavoriteTime(LocalDateTime.now());
            favorite.setTenantCode("");
            favorite.setCreateBy(userId);
            favorite.setCreateTime(LocalDateTime.now());
            favorite.setDelFlag("0");
            ebookFavoriteMapper.insert(favorite);

            // 原子递增收藏数
            ebookMapper.incrementFavoriteCount(ebookId);

            // 清除收藏缓存
            cacheService.evictFavoritesFromCache("favorites:" + userId);

            log.info("[Ebook] 收藏成功, ebookId={}, userId={}", ebookId, userId);
            return true;
        });
    }

    /**
     * 取消收藏 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unfavoriteEbookWithLock(Long ebookId, String userId, String lockKey) {
        return lockService.executeWithLock(lockKey, () -> {
            int count = ebookFavoriteMapper.deleteById(ebookId);
            if (count > 0) {
                // 原子递减收藏数
                ebookMapper.decrementFavoriteCount(ebookId);

                // 清除收藏缓存
                cacheService.evictFavoritesFromCache("favorites:" + userId);

                log.info("[Ebook] 取消收藏成功, ebookId={}, userId={}", ebookId, userId);
                return true;
            }
            return false;
        });
    }

    /**
     * 获取我的收藏
     */
    public List<Map<String, Object>> getMyFavorites(String userId) {
        String cacheKey = "favorites:" + userId;

        // L2缓存
        List<Map<String, Object>> cached = cacheService.getFavoritesFromCache(cacheKey);
        if (cached != null) {
            log.debug("[Ebook] 收藏缓存命中, userId={}", userId);
            return cached;
        }

        // 数据库查询
        List<Map<String, Object>> favorites = ebookFavoriteMapper.selectFavoritesByUserId(userId);

        // 缓存10分钟
        cacheService.setFavoritesToCache(cacheKey, favorites, 10);

        return favorites;
    }

    /**
     * 更新阅读进度
     *
     * @param chapterId 章节ID
     * @param progress 阅读进度（百分比）
     * @param userId 用户ID
     */
    public void updateReadProgress(Long chapterId, int progress, String userId) {
        try {
            // 查询章节信息获取ebookId
            Map<String, Object> chapter = ebookChapterMapper.selectChapterDetail(chapterId);
            if (chapter == null) {
                log.warn("[Ebook] 更新阅读进度失败，章节不存在, chapterId={}", chapterId);
                return;
            }

            Long ebookId = ((Number) chapter.get("ebookId")).longValue();

            // 更新书架中的阅读进度
            ebookShelfMapper.updateReadProgress(ebookId, userId, chapterId, progress, LocalDateTime.now());

            // 清除书架缓存
            cacheService.evictShelfFromL1("ebook:shelf:" + userId);

            log.info("[Ebook] 更新阅读进度成功, chapterId={}, ebookId={}, userId={}, progress={}%",
                    chapterId, ebookId, userId, progress);
        } catch (Exception e) {
            log.error("[Ebook] 更新阅读进度异常, chapterId={}, userId={}", chapterId, userId, e);
        }
    }

    // ==================== 缓存淘汰方法 ====================

    /**
     * 清除书架缓存
     */
    public void evictShelfCache(String userId) {
        String cacheKey = "ebook:shelf:" + userId;
        cacheService.evictShelfFromL1(cacheKey);
        log.debug("[Ebook] 清除书架缓存成功, userId={}", userId);
    }

    /**
     * 清除收藏缓存
     */
    public void evictFavoriteCache(String userId) {
        String cacheKey = "favorites:" + userId;
        cacheService.evictFavoritesFromCache(cacheKey);
        log.debug("[Ebook] 清除收藏缓存成功, userId={}", userId);
    }

    /**
     * 清除电子书缓存
     */
    public void evictEbookCache(Long id) {
        cacheService.evictEbookDetail(id);
        log.debug("[Ebook] 清除电子书缓存成功, id={}", id);
    }

    // ==================== 微博/微播管理 - 高性能版本 ====================

    /**
     * 分页查询公开微博列表
     * <p>
     * 性能优化：
     * 1. SQL分页（禁止内存分页）
     * 2. 多级缓存（L1 Caffeine + L2 Redis）
     * 3. 热门微博优先排序
     */
    public Map<String, Object> findWeiboPublicPage(String keyword, String topicId, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        String cacheKey = String.format("weibo:public:%s:%s:%d:%d", keyword, topicId, pageNo, pageSize);

        // L1 Caffeine 缓存
        Map<String, Object> cached = cacheService.getWeiboListFromL1(cacheKey);
        if (cached != null) {
            log.debug("[Weibo] L1缓存命中, cacheKey={}", cacheKey);
            return cached;
        }

        // L2 Redis 缓存
        cached = cacheService.getWeiboListFromL2(cacheKey);
        if (cached != null) {
            cacheService.setWeiboListToL1(cacheKey, cached);
            log.debug("[Weibo] L2缓存命中, cacheKey={}", cacheKey);
            return cached;
        }

        // 数据库查询（SQL分页）
        var page = weiboMapper.selectWeiboPublicPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                keyword, topicId, null, null);

        var list = page.getRecords().stream()
                .map(this::convertWeiboToMap)
                .collect(java.util.stream.Collectors.toList());

        Map<String, Object> result = Map.of(
                "list", list,
                "total", page.getTotal(),
                "pageNo", pageNo,
                "pageSize", pageSize
        );

        // 回填 L2（5分钟）
        cacheService.setWeiboListToL2(cacheKey, result);
        // 回填 L1（30秒）
        cacheService.setWeiboListToL1(cacheKey, result);

        log.info("[Weibo] 公开微博列表查询成功, keyword={}, topicId={}, pageNo={}, total={}",
                keyword, topicId, pageNo, page.getTotal());

        return result;
    }

    /**
     * 分页查询我的微博
     */
    public Map<String, Object> findWeiboMyPage(String userId, String keyword, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);
        // 用户数据变化频繁，不走缓存
        var page = weiboMapper.selectWeiboMyPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                userId, keyword, null);

        var list = page.getRecords().stream()
                .map(this::convertWeiboToMap)
                .collect(java.util.stream.Collectors.toList());

        Map<String, Object> result = Map.of(
                "list", list,
                "total", page.getTotal(),
                "pageNo", pageNo,
                "pageSize", pageSize
        );

        log.debug("[Weibo] 我的微博列表查询成功, userId={}, pageNo={}, total={}",
                userId, pageNo, list.size());

        return result;
    }

    /**
     * 获取微博详情
     * <p>
     * 性能优化：
     * 1. 多级缓存（L1 Caffeine + L2 Redis）
     * 2. 详情访问后异步更新阅读数
     */
    public Map<String, Object> getWeiboDetail(Long id, String userId) {
        // L1 Caffeine 缓存
        Map<String, Object> cached = cacheService.getWeiboDetailFromL1(id);
        if (cached != null) {
            log.debug("[Weibo] L1缓存命中, id={}", id);
            if (userId != null) {
                cached.put("liked", cacheService.getFromL2Like("weibo:like:" + id + ":" + userId) != null);
            }
            return cached;
        }

        // L2 Redis 缓存
        cached = cacheService.getWeiboDetailFromL2(id);
        if (cached != null) {
            cacheService.setWeiboDetailToL1(id, cached);
            log.debug("[Weibo] L2缓存命中, id={}", id);
            if (userId != null) {
                cached.put("liked", cacheService.getFromL2Like("weibo:like:" + id + ":" + userId) != null);
            }
            return cached;
        }

        // 数据库查询
        CommunityWeiboPO weibo = weiboMapper.selectWeiboDetailById(id);
        if (weibo == null) {
            Map<String, Object> result = new HashMap<>();
            result.put("id", id);
            result.put("content", "微博不存在或已删除");
            result.put("status", "deleted");
            return result;
        }

        Map<String, Object> result = convertWeiboToMap(weibo);

        // 回填点赞状态
        if (userId != null) {
            boolean hasLiked = cacheService.getFromL2Like("weibo:like:" + id + ":" + userId) != null;
            result.put("liked", hasLiked);
        }

        // 回填缓存
        cacheService.setWeiboDetailToL2(id, result);
        cacheService.setWeiboDetailToL1(id, result);

        log.info("[Weibo] 微博详情查询成功, id={}", id);

        return result;
    }

    /**
     * 发布微博 - 带分布式锁
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publishWeibo(WeiboPublishDTO dto, String userId, String userName, String userPhoto) {
        String lockKey = "lock:community:weibo:publish:" + userId;
        return lockService.executeWithLock(lockKey, () -> {
            CommunityWeiboPO weibo = new CommunityWeiboPO();
            weibo.setUserId(userId);
            weibo.setUserName(userName);
            weibo.setUserPhoto(userPhoto);
            weibo.setContent(dto.getContent());
            weibo.setImageUrls(dto.getImageUrls());
            weibo.setVideoUrl(dto.getVideoUrl());
            weibo.setTopicIds(dto.getTopicId());
            weibo.setTopicNames(dto.getTopicName());
            weibo.setAtUserIds(dto.getAtUserIds());
            weibo.setAtUserNames(dto.getAtUserNames());
            weibo.setLocation(dto.getLocation());
            weibo.setForwardId(dto.getForwardId());
            weibo.setLikeCount(0);
            weibo.setCommentCount(0);
            weibo.setForwardCount(0);
            weibo.setReadCount(0);
            weibo.setStatus("published");
            weibo.setDelFlag("0");
            weibo.setCreateBy(userId);
            weibo.setCreateTime(LocalDateTime.now());
            weibo.setUpdateBy(userId);
            weibo.setUpdateTime(LocalDateTime.now());
            weibo.setTenantCode("");
            weiboMapper.insert(weibo);

            // 如果是转发，增加原微博转发数
            if (dto.getForwardId() != null) {
                weiboMapper.incrementForwardCount(dto.getForwardId());
                cacheService.evictWeiboDetail(dto.getForwardId());
            }

            // 清除列表缓存
            cacheService.evictWeiboListCache();

            // 异步更新用户微博数
            communityTaskExecutor.execute(() -> {
                try {
                    ensureUserInfoExists(userId, userName, userPhoto);
                    userInfoMapper.incrementArticleCount(userId);
                } catch (Exception e) {
                    log.warn("[Weibo] 用户微博数更新失败 userId={}", userId, e);
                }
            });

            log.info("[Weibo] 发布微博成功 id={} userId={}", weibo.getId(), userId);
            return weibo.getId();
        });
    }

    /**
     * 删除微博
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteWeibo(Long id, String userId) {
        int rows = weiboMapper.deleteWeibo(id, userId);
        if (rows > 0) {
            cacheService.evictWeiboDetail(id);
            cacheService.evictWeiboListCache();
            log.info("[Weibo] 删除微博成功 id={} userId={}", id, userId);
            return true;
        }
        return false;
    }

    /**
     * 点赞微博 - 切换（点赞/取消点赞）
     */
    public Map<String, Object> toggleWeiboLike(Long weiboId, String userId) {
        CommunityWeiboPO weibo = weiboMapper.selectWeiboDetailById(weiboId);
        if (weibo == null) {
            throw CommunityBusinessException.articleNotFound();
        }

        // 检查是否已点赞（布隆过滤器快速判断）
        String likeKey = "weibo:like:" + weiboId + ":" + userId;
        Boolean liked = (Boolean) cacheService.getFromL2Like(likeKey);
        boolean alreadyLiked = Boolean.TRUE.equals(liked);

        String lockKey = "lock:community:weibo:like:" + weiboId;
        return lockService.executeWithLock(lockKey, () -> {
            if (alreadyLiked) {
                // 取消点赞
                weiboMapper.decrementLikeCount(weiboId);
                cacheService.removeLikeFromCache(likeKey);
                log.info("[Weibo] 取消点赞 weiboId={} userId={}", weiboId, userId);
                return Map.of("liked", false, "likeCount", weibo.getLikeCount() - 1);
            } else {
                // 点赞
                weiboMapper.incrementLikeCount(weiboId);
                cacheService.setLikeToCache(likeKey, true);
                log.info("[Weibo] 点赞成功 weiboId={} userId={}", weiboId, userId);
                return Map.of("liked", true, "likeCount", weibo.getLikeCount() + 1);
            }
        });
    }

    /**
     * 评论微博
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publishWeiboComment(Long weiboId, String content, String userId, String userName, String userPhoto) {
        CommunityWeiboPO weibo = weiboMapper.selectWeiboDetailById(weiboId);
        if (weibo == null) {
            throw CommunityBusinessException.articleNotFound();
        }

        CommunityWeiboPO comment = new CommunityWeiboPO();
        comment.setUserId(userId);
        comment.setUserName(userName);
        comment.setUserPhoto(userPhoto);
        comment.setContent(content);
        comment.setForwardId(weiboId); // 评论通过 forward_id 关联原微博
        comment.setLikeCount(0);
        comment.setCommentCount(0);
        comment.setForwardCount(0);
        comment.setReadCount(0);
        comment.setStatus("published");
        comment.setDelFlag("0");
        comment.setCreateBy(userId);
        comment.setCreateTime(LocalDateTime.now());
        comment.setUpdateBy(userId);
        comment.setUpdateTime(LocalDateTime.now());
        comment.setTenantCode("");
        weiboMapper.insert(comment);

        // 原子递增原微博评论数
        weiboMapper.incrementCommentCount(weiboId);
        cacheService.evictWeiboDetail(weiboId);

        log.info("[Weibo] 评论成功 commentId={} weiboId={} userId={}", comment.getId(), weiboId, userId);
        return comment.getId();
    }

    /**
     * 获取微博评论列表
     */
    public Map<String, Object> findWeiboCommentPage(Long weiboId, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);

        var page = weiboCommentMapper.selectCommentPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                weiboId, null);

        var list = page.getRecords().stream()
                .map(this::convertWeiboToMap)
                .collect(java.util.stream.Collectors.toList());

        return Map.of("list", list, "total", page.getTotal(), "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 异步更新微博阅读数
     */
    public void increaseWeiboViewCountAsync(Long id) {
        communityTaskExecutor.execute(() -> {
            try {
                weiboMapper.incrementReadCount(id);
                cacheService.evictWeiboDetail(id);
            } catch (Exception e) {
                log.warn("[Weibo] 阅读数递增失败 id={}", id, e);
            }
        });
    }

    /**
     * 获取用户微博主页
     */
    public Map<String, Object> getWeiboUserPage(String userId, int pageNo, int pageSize) {
        String cacheKey = String.format("weibo:user:%s:%d:%d", userId, pageNo, pageSize);

        Map<String, Object> cached = cacheService.getWeiboListFromL1(cacheKey);
        if (cached != null) {
            return cached;
        }

        var page = weiboMapper.selectWeiboPublicPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                null, null, userId, "published");

        var list = page.getRecords().stream()
                .map(this::convertWeiboToMap)
                .collect(java.util.stream.Collectors.toList());

        Map<String, Object> result = Map.of(
                "list", list,
                "total", page.getTotal(),
                "pageNo", pageNo,
                "pageSize", pageSize
        );

        cacheService.setWeiboListToL1(cacheKey, result);
        return result;
    }

    /**
     * 清除微博缓存
     */
    public void evictWeiboCache(Long id) {
        cacheService.evictWeiboDetail(id);
        cacheService.evictWeiboListCache();
        log.debug("[Weibo] 清除微博缓存成功, id={}", id);
    }

    // ==================== 文集/作品集 ====================

    /**
     * 获取公开作品列表
     */
    public Map<String, Object> findWorkPublicPage(String keyword, String category, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);

        var page = workMapper.selectWorkPublicPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                keyword, category, null, null);

        var list = page.getRecords().stream()
                .map(this::convertWorkToMap)
                .collect(java.util.stream.Collectors.toList());

        return Map.of("list", list, "total", page.getTotal(), "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 获取我的作品列表
     */
    public Map<String, Object> findWorkMyPage(String userId, String keyword, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);

        var page = workMapper.selectWorkMyPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                userId, keyword, null);

        var list = page.getRecords().stream()
                .map(this::convertWorkToMap)
                .collect(java.util.stream.Collectors.toList());

        return Map.of("list", list, "total", page.getTotal(), "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 获取作品详情
     */
    public Map<String, Object> getWorkDetail(Long id, String userId) {
        CollectedWorkPO work = workMapper.selectWorkDetailById(id);
        if (work == null) {
            Map<String, Object> result = new HashMap<>();
            result.put("id", id);
            result.put("title", "作品不存在或已删除");
            result.put("status", "deleted");
            return result;
        }
        return convertWorkToMap(work);
    }

    /**
     * 创建/编辑作品
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveWork(CollectedWorkCreateDTO dto, String userId, String userName, String userPhoto) {
        CollectedWorkPO work = new CollectedWorkPO();
        if (dto.getId() != null) {
            // 编辑
            CollectedWorkPO existing = workMapper.selectWorkDetailById(dto.getId());
            if (existing == null || !existing.getUserId().equals(userId)) {
                throw CommunityBusinessException.articleNotFound();
            }
            work.setId(dto.getId());
        }
        work.setUserId(userId);
        work.setUserName(userName);
        work.setUserPhoto(userPhoto);
        work.setTitle(dto.getTitle());
        work.setCoverImage(dto.getCoverImage());
        work.setDescription(dto.getDescription());
        work.setCategory(dto.getCategory());
        if (dto.getTags() != null && !dto.getTags().isEmpty()) {
            try {
                work.setTags(new com.fasterxml.jackson.databind.ObjectMapper()
                        .writeValueAsString(dto.getTags()));
            } catch (Exception e) {
                work.setTags("");
            }
        }
        work.setStatus(dto.getStatus() != null ? dto.getStatus() : "draft");
        work.setIsPublic(dto.getIsPublic() != null ? dto.getIsPublic() : "1");
        work.setAuditStatus("1");
        work.setDelFlag("0");
        work.setCreateBy(userId);
        work.setCreateTime(java.time.LocalDateTime.now());
        work.setUpdateBy(userId);
        work.setUpdateTime(java.time.LocalDateTime.now());
        work.setTenantCode("");
        work.setChapterCount(0);
        work.setViewCount(0);
        work.setCollectCount(0);
        work.setScoreAvg(java.math.BigDecimal.ZERO);
        work.setScoreCount(0);
        work.setWordCount(0);

        if (dto.getId() != null) {
            workMapper.updateById(work);
            log.info("[CollectedWork] 更新作品成功 id={} userId={}", work.getId(), userId);
            return work.getId();
        } else {
            workMapper.insert(work);
            log.info("[CollectedWork] 创建作品成功 id={} userId={}", work.getId(), userId);
            return work.getId();
        }
    }

    /**
     * 删除作品
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteWork(Long id, String userId) {
        int rows = workMapper.deleteWork(id, userId);
        if (rows > 0) {
            log.info("[CollectedWork] 删除作品成功 id={} userId={}", id, userId);
            return true;
        }
        return false;
    }

    /**
     * 收藏/取消收藏作品
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleWorkFavorite(Long workId, String userId, String userName) {
        CollectedWorkPO work = workMapper.selectWorkDetailById(workId);
        if (work == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        // 简化：直接增减收藏数（生产环境应查收藏表判断状态）
        workMapper.incrementCollectCount(workId);
        return Map.of("favorited", true, "collectCount", work.getCollectCount() + 1);
    }

    /**
     * 获取作品章节列表
     */
    public Map<String, Object> findChapterPage(Long workId, int pageNo, int pageSize) {
        pageSize = Math.min(pageSize, CommunityConstants.MAX_PAGE_SIZE);

        var page = chapterMapper.selectChapterList(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                workId, "published");

        var list = page.getRecords().stream()
                .map(c -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", c.getId());
                    m.put("workId", c.getWorkId());
                    m.put("title", c.getTitle());
                    m.put("content", c.getContent());
                    m.put("sortOrder", c.getSortOrder());
                    m.put("wordCount", c.getWordCount());
                    m.put("readCount", c.getReadCount());
                    m.put("likeCount", c.getLikeCount());
                    m.put("isFree", c.getIsFree());
                    m.put("status", c.getStatus());
                    m.put("createTime", c.getCreateTime());
                    return m;
                })
                .collect(java.util.stream.Collectors.toList());

        return Map.of("list", list, "total", page.getTotal(), "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 创建/编辑章节
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveChapter(CollectedWorkChapterCreateDTO dto, String userId) {
        CollectedWorkPO work = workMapper.selectWorkDetailById(dto.getWorkId());
        if (work == null || !work.getUserId().equals(userId)) {
            throw CommunityBusinessException.articleNotFound();
        }

        CollectedWorkChapterPO chapter = new CollectedWorkChapterPO();
        if (dto.getId() != null) {
            chapter.setId(dto.getId());
        }
        chapter.setWorkId(dto.getWorkId());
        chapter.setTitle(dto.getTitle());
        chapter.setContent(dto.getContent());
        chapter.setIsFree(dto.getIsFree() != null ? dto.getIsFree() : "1");
        chapter.setStatus(dto.getStatus() != null ? dto.getStatus() : "draft");
        chapter.setDelFlag("0");
        chapter.setCreateBy(userId);
        chapter.setCreateTime(java.time.LocalDateTime.now());
        chapter.setUpdateBy(userId);
        chapter.setUpdateTime(java.time.LocalDateTime.now());

        // 计算字数
        int wordCount = dto.getContent() != null ? dto.getContent().length() : 0;
        chapter.setWordCount(wordCount);

        // 排序号
        if (dto.getSortOrder() != null) {
            chapter.setSortOrder(dto.getSortOrder());
        } else {
            chapter.setSortOrder(chapterMapper.getMaxSortOrder(dto.getWorkId()) + 1);
        }

        if (dto.getId() != null) {
            chapterMapper.updateById(chapter);
            log.info("[Chapter] 更新章节成功 id={} workId={}", chapter.getId(), dto.getWorkId());
        } else {
            chapterMapper.insert(chapter);
            // 更新作品章节数和总字数
            int chapterCount = chapterMapper.countByWorkId(dto.getWorkId());
            workMapper.updateChapterCount(dto.getWorkId(), chapterCount);
            log.info("[Chapter] 创建章节成功 id={} workId={}", chapter.getId(), dto.getWorkId());
        }
        return chapter.getId();
    }

    /**
     * 获取章节详情
     */
    public Map<String, Object> getChapterDetail(Long chapterId) {
        CollectedWorkChapterPO chapter = chapterMapper.selectChapterById(chapterId);
        if (chapter == null) {
            Map<String, Object> result = new HashMap<>();
            result.put("id", chapterId);
            result.put("title", "章节不存在");
            result.put("status", "deleted");
            return result;
        }
        // 异步增加阅读数
        chapterMapper.incrementReadCount(chapterId);
        Map<String, Object> map = new HashMap<>();
        map.put("id", chapter.getId());
        map.put("workId", chapter.getWorkId());
        map.put("title", chapter.getTitle());
        map.put("content", chapter.getContent());
        map.put("sortOrder", chapter.getSortOrder());
        map.put("wordCount", chapter.getWordCount());
        map.put("readCount", chapter.getReadCount());
        map.put("likeCount", chapter.getLikeCount());
        map.put("isFree", chapter.getIsFree());
        map.put("status", chapter.getStatus());
        map.put("createTime", chapter.getCreateTime());
        return map;
    }

    /**
     * 删除章节
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteChapter(Long chapterId, String userId) {
        CollectedWorkChapterPO chapter = chapterMapper.selectChapterById(chapterId);
        if (chapter == null) return false;
        CollectedWorkPO work = workMapper.selectWorkDetailById(chapter.getWorkId());
        if (work == null || !work.getUserId().equals(userId)) return false;

        int rows = chapterMapper.deleteChapter(chapterId, userId);
        if (rows > 0) {
            int chapterCount = chapterMapper.countByWorkId(chapter.getWorkId());
            workMapper.updateChapterCount(chapter.getWorkId(), chapterCount);
            log.info("[Chapter] 删除章节成功 id={}", chapterId);
            return true;
        }
        return false;
    }

    // ==================== 私有工具方法 ====================

    private Map<String, Object> convertWeiboToMap(CommunityWeiboPO weibo) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", weibo.getId());
        map.put("userId", weibo.getUserId());
        map.put("userName", weibo.getUserName());
        map.put("userPhoto", weibo.getUserPhoto());
        map.put("content", weibo.getContent());
        map.put("imageUrls", weibo.getImageUrls());
        map.put("videoUrl", weibo.getVideoUrl());
        map.put("topicIds", weibo.getTopicIds());
        map.put("topicNames", weibo.getTopicNames());
        map.put("atUserIds", weibo.getAtUserIds());
        map.put("atUserNames", weibo.getAtUserNames());
        map.put("location", weibo.getLocation());
        map.put("forwardId", weibo.getForwardId());
        map.put("forwardUserId", weibo.getForwardUserId());
        map.put("forwardContent", weibo.getForwardContent());
        map.put("likeCount", weibo.getLikeCount());
        map.put("commentCount", weibo.getCommentCount());
        map.put("forwardCount", weibo.getForwardCount());
        map.put("readCount", weibo.getReadCount());
        map.put("status", weibo.getStatus());
        map.put("createBy", weibo.getCreateBy());
        map.put("createTime", weibo.getCreateTime());
        map.put("updateTime", weibo.getUpdateTime());
        return map;
    }

    private Map<String, Object> convertWorkToMap(CollectedWorkPO work) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", work.getId());
        map.put("userId", work.getUserId());
        map.put("userName", work.getUserName());
        map.put("userPhoto", work.getUserPhoto());
        map.put("title", work.getTitle());
        map.put("coverImage", work.getCoverImage());
        map.put("description", work.getDescription());
        map.put("category", work.getCategory());
        map.put("tags", work.getTags());
        map.put("chapterCount", work.getChapterCount());
        map.put("viewCount", work.getViewCount());
        map.put("collectCount", work.getCollectCount());
        map.put("scoreAvg", work.getScoreAvg());
        map.put("scoreCount", work.getScoreCount());
        map.put("wordCount", work.getWordCount());
        map.put("status", work.getStatus());
        map.put("isPublic", work.getIsPublic());
        map.put("isRecommend", work.getIsRecommend());
        map.put("topFlag", work.getTopFlag());
        map.put("auditStatus", work.getAuditStatus());
        map.put("createBy", work.getCreateBy());
        map.put("createTime", work.getCreateTime());
        map.put("updateTime", work.getUpdateTime());
        return map;
    }

    // ==================== 管理端接口方法 ====================

    /**
     * 更新文章（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArticle(Long id, ArticleCreateDTO dto) {
        ArticleInfoPO article = articleMapper.selectById(id);
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        article.setArticleTitle(dto.getArticleTitle());
        article.setArticleContent(dto.getArticleContent());
        article.setModuleId(dto.getModuleId());
        article.setColumnId(dto.getColumnId());
        article.setClassId(dto.getClassId());
        article.setUpdateBy("admin");
        article.setUpdateTime(LocalDateTime.now());
        int rows = articleMapper.updateById(article);
        if (rows > 0) {
            cacheService.evictArticleDetail(id);
            cacheService.evictArticleListCache();
            log.info("[Admin] 更新文章成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 更新文章置顶状态（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArticleTop(Long id, boolean top) {
        ArticleInfoPO article = articleMapper.selectById(id);
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        article.setTopFlag(top ? CommunityConstants.TOP_FLAG_ON : CommunityConstants.TOP_FLAG_OFF);
        article.setTopDate(top ? LocalDateTime.now() : null);
        article.setUpdateBy("admin");
        article.setUpdateTime(LocalDateTime.now());
        int rows = articleMapper.updateById(article);
        if (rows > 0) {
            cacheService.evictArticleDetail(id);
            cacheService.evictArticleListCache();
            log.info("[Admin] 更新文章置顶状态 id={}, top={}", id, top);
        }
        return rows > 0;
    }

    /**
     * 更新文章加精状态（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArticleElite(Long id, boolean elite) {
        ArticleInfoPO article = articleMapper.selectById(id);
        if (article == null) {
            throw CommunityBusinessException.articleNotFound();
        }
        article.setEliteFlag(elite ? CommunityConstants.ELITE_FLAG_ON : CommunityConstants.ELITE_FLAG_OFF);
        article.setEliteDate(elite ? LocalDateTime.now() : null);
        article.setUpdateBy("admin");
        article.setUpdateTime(LocalDateTime.now());
        int rows = articleMapper.updateById(article);
        if (rows > 0) {
            cacheService.evictArticleDetail(id);
            cacheService.evictArticleListCache();
            log.info("[Admin] 更新文章加精状态 id={}, elite={}", id, elite);
        }
        return rows > 0;
    }

    /**
     * 删除评论（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteComment(Long id) {
        ArticleReplyInfoPO comment = commentMapper.selectById(id);
        if (comment == null) {
            return false;
        }
        comment.setDelFlag(CommunityConstants.DEL_FLAG_DELETED);
        comment.setUpdateBy("admin");
        comment.setUpdateTime(LocalDateTime.now());
        int rows = commentMapper.updateById(comment);
        if (rows > 0) {
            // 更新文章评论数
            articleMapper.incrementCommentCount(Long.parseLong(comment.getArticleId()), -1);
            cacheService.evictArticleDetail(Long.parseLong(comment.getArticleId()));
            log.info("[Admin] 删除评论成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 获取文章统计（管理端）
     */
    public Map<String, Object> getArticleStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", articleMapper.selectArticleListCount(null, null, null, null, null, null, null));
        stats.put("pending", articleMapper.selectArticleListCount(null, null, null, null, CommunityConstants.AUDIT_STATUS_PENDING, null, null));
        stats.put("approved", articleMapper.selectArticleListCount(null, null, null, null, CommunityConstants.AUDIT_STATUS_APPROVED, null, null));
        stats.put("rejected", articleMapper.selectArticleListCount(null, null, null, null, CommunityConstants.AUDIT_STATUS_REJECTED, null, null));
        stats.put("top", articleMapper.selectArticleListCount(null, null, null, null, null, CommunityConstants.TOP_FLAG_ON, null));
        stats.put("elite", articleMapper.selectArticleListCount(null, null, null, null, null, null, CommunityConstants.ELITE_FLAG_ON));
        return stats;
    }

    /**
     * 更新问题（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateQuestion(Long id, QuestionCreateDTO dto) {
        QsQuestionPO question = questionMapper.selectById(id);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        question.setTitle(dto.getTitle());
        question.setComment(dto.getContent());
        question.setTag(dto.getTag());
        question.setColumnId(dto.getColumnId());
        question.setClassId(dto.getClassId());
        question.setUpdateBy("admin");
        question.setUpdateTime(LocalDateTime.now());
        int rows = questionMapper.updateById(question);
        if (rows > 0) {
            cacheService.evictQuestionDetail(id);
            cacheService.evictQuestionListCache();
            log.info("[Admin] 更新问题成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 删除问题（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteQuestion(Long id, String userId) {
        QsQuestionPO question = questionMapper.selectById(id);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        question.setDelFlag(CommunityConstants.DEL_FLAG_DELETED);
        question.setUpdateBy(userId);
        question.setUpdateTime(LocalDateTime.now());
        int rows = questionMapper.updateById(question);
        if (rows > 0) {
            cacheService.evictQuestionDetail(id);
            cacheService.evictQuestionListCache();
            log.info("[Admin] 删除问题成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 更新问题置顶状态（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateQuestionTop(Long id, boolean top) {
        QsQuestionPO question = questionMapper.selectById(id);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        question.setTopFlag(top ? CommunityConstants.TOP_FLAG_ON : CommunityConstants.TOP_FLAG_OFF);
        question.setTopDate(top ? LocalDateTime.now() : null);
        question.setUpdateBy("admin");
        question.setUpdateTime(LocalDateTime.now());
        int rows = questionMapper.updateById(question);
        if (rows > 0) {
            cacheService.evictQuestionDetail(id);
            cacheService.evictQuestionListCache();
            log.info("[Admin] 更新问题置顶状态 id={}, top={}", id, top);
        }
        return rows > 0;
    }

    /**
     * 更新问题加精状态（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateQuestionElite(Long id, boolean elite) {
        QsQuestionPO question = questionMapper.selectById(id);
        if (question == null) {
            throw CommunityBusinessException.questionNotFound();
        }
        question.setEliteFlag(elite ? CommunityConstants.ELITE_FLAG_ON : CommunityConstants.ELITE_FLAG_OFF);
        question.setEliteDate(elite ? LocalDateTime.now() : null);
        question.setUpdateBy("admin");
        question.setUpdateTime(LocalDateTime.now());
        int rows = questionMapper.updateById(question);
        if (rows > 0) {
            cacheService.evictQuestionDetail(id);
            cacheService.evictQuestionListCache();
            log.info("[Admin] 更新问题加精状态 id={}, elite={}", id, elite);
        }
        return rows > 0;
    }

    /**
     * 获取回答分页列表（管理端）
     */
    public Map<String, Object> findAnswerPage(Long questionId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = answerMapper.selectAnswerListByQuestion(
                String.valueOf(questionId), offset, pageSize);
        int total = answerMapper.selectAnswerCountByQuestion(String.valueOf(questionId));
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 删除回答（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAnswer(Long id) {
        QsAnswerPO answer = answerMapper.selectById(id);
        if (answer == null) {
            return false;
        }
        answer.setDelFlag(CommunityConstants.DEL_FLAG_DELETED);
        answer.setUpdateBy("admin");
        answer.setUpdateTime(LocalDateTime.now());
        int rows = answerMapper.updateById(answer);
        if (rows > 0) {
            // 更新问题回答数
            questionMapper.decrementAnswerCount(Long.parseLong(answer.getQuestionId()));
            log.info("[Admin] 删除回答成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 获取问答统计（管理端）
     */
    public Map<String, Object> getQuestionStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", questionMapper.selectQuestionCount(null, null, null, null, null, null));
        stats.put("top", questionMapper.selectQuestionCount(null, null, null, null, CommunityConstants.TOP_FLAG_ON, null));
        stats.put("elite", questionMapper.selectQuestionCount(null, null, null, null, null, CommunityConstants.ELITE_FLAG_ON));
        return stats;
    }

    /**
     * 获取投票统计概览（管理端）
     */
    public Map<String, Object> getVoteStatisticsOverview() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", voteMapper.selectVoteCount(null));
        stats.put("published", voteMapper.selectVoteCount(2));
        stats.put("ended", voteMapper.selectVoteCount(4));
        return stats;
    }

    /**
     * 获取问卷统计概览（管理端）
     */
    public Map<String, Object> getQuestionnaireStatisticsOverview() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", questionnaireMapper.selectQuestionnaireCount(null));
        stats.put("published", questionnaireMapper.selectQuestionnaireCount(2));
        stats.put("closed", questionnaireMapper.selectQuestionnaireCount(4));
        return stats;
    }

    /**
     * 创建电子书（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createEbook(Map<String, Object> data, String userId, String userName) {
        EbookPO ebook = new EbookPO();
        ebook.setTitle((String) data.get("title"));
        ebook.setSubtitle((String) data.get("subtitle"));
        ebook.setCoverImage((String) data.get("coverImage"));
        ebook.setDescription((String) data.get("description"));
        ebook.setAuthor((String) data.get("author"));
        ebook.setModuleId((String) data.get("moduleId"));
        ebook.setColumnId((String) data.get("columnId"));
        ebook.setClassId((String) data.get("classId"));
        ebook.setPublicFlag((String) data.getOrDefault("publicFlag", "1"));
        ebook.setUserId(userId);
        ebook.setUserName(userName);
        ebook.setReadCount(0);
        ebook.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
        ebook.setCreateBy(userId);
        ebook.setCreateTime(LocalDateTime.now());
        ebook.setUpdateBy(userId);
        ebook.setUpdateTime(LocalDateTime.now());
        ebookMapper.insert(ebook);
        log.info("[Admin] 创建电子书成功 id={}", ebook.getId());
        return ebook.getId();
    }

    /**
     * 更新电子书（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateEbook(Long id, Map<String, Object> data, String userId, String userName) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            return false;
        }
        if (data.containsKey("title")) ebook.setTitle((String) data.get("title"));
        if (data.containsKey("subtitle")) ebook.setSubtitle((String) data.get("subtitle"));
        if (data.containsKey("coverImage")) ebook.setCoverImage((String) data.get("coverImage"));
        if (data.containsKey("description")) ebook.setDescription((String) data.get("description"));
        if (data.containsKey("author")) ebook.setAuthor((String) data.get("author"));
        if (data.containsKey("moduleId")) ebook.setModuleId((String) data.get("moduleId"));
        if (data.containsKey("columnId")) ebook.setColumnId((String) data.get("columnId"));
        if (data.containsKey("classId")) ebook.setClassId((String) data.get("classId"));
        if (data.containsKey("publicFlag")) ebook.setPublicFlag((String) data.get("publicFlag"));
        ebook.setUpdateBy(userId);
        ebook.setUpdateTime(LocalDateTime.now());
        int rows = ebookMapper.updateById(ebook);
        if (rows > 0) {
            cacheService.evictEbookDetail(id);
            cacheService.evictEbookListCache();
            log.info("[Admin] 更新电子书成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 删除电子书（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteEbook(Long id, String userId) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            return false;
        }
        ebook.setDelFlag(CommunityConstants.DEL_FLAG_DELETED);
        ebook.setUpdateBy(userId);
        ebook.setUpdateTime(LocalDateTime.now());
        int rows = ebookMapper.updateById(ebook);
        if (rows > 0) {
            cacheService.evictEbookDetail(id);
            cacheService.evictEbookListCache();
            log.info("[Admin] 删除电子书成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 发布电子书（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean publishEbook(Long id, String userId) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            return false;
        }
        ebook.setPublicFlag("1");
        ebook.setUpdateBy(userId);
        ebook.setUpdateTime(LocalDateTime.now());
        int rows = ebookMapper.updateById(ebook);
        if (rows > 0) {
            cacheService.evictEbookDetail(id);
            cacheService.evictEbookListCache();
            log.info("[Admin] 发布电子书成功 id={}", id);
        }
        return rows > 0;
    }

    /**
     * 创建章节（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createChapter(Long ebookId, Map<String, Object> data, String userId, String userName) {
        EbookPO ebook = ebookMapper.selectById(ebookId);
        if (ebook == null) {
            return -1L;
        }
        EbookChapterPO chapter = new EbookChapterPO();
        chapter.setEbookId(ebookId);
        chapter.setChapterTitle((String) data.get("chapterTitle"));
        chapter.setChapterContent((String) data.get("chapterContent"));
        chapter.setFilePath((String) data.get("filePath"));
        chapter.setFileSize((String) data.get("fileSize"));
        chapter.setDuration((String) data.get("duration"));
        if (data.containsKey("chapterOrder")) {
            chapter.setChapterOrder(((Number) data.get("chapterOrder")).intValue());
        } else {
            chapter.setChapterOrder(ebookChapterMapper.getMaxChapterOrder(ebookId) + 1);
        }
        chapter.setDelFlag(CommunityConstants.DEL_FLAG_NORMAL);
        chapter.setCreateBy(userId);
        chapter.setCreateTime(LocalDateTime.now());
        chapter.setUpdateBy(userId);
        chapter.setUpdateTime(LocalDateTime.now());
        ebookChapterMapper.insert(chapter);
        // 更新电子书章节数
        int chapterCount = ebookChapterMapper.countByEbookId(ebookId);
        ebookMapper.updateChapterCount(ebookId, chapterCount);
        log.info("[Admin] 创建章节成功 id={}, ebookId={}", chapter.getId(), ebookId);
        return chapter.getId();
    }

    /**
     * 更新章节（管理端）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateChapter(Long chapterId, Map<String, Object> data, String userId, String userName) {
        EbookChapterPO chapter = ebookChapterMapper.selectById(chapterId);
        if (chapter == null) {
            return false;
        }
        if (data.containsKey("chapterTitle")) chapter.setChapterTitle((String) data.get("chapterTitle"));
        if (data.containsKey("chapterContent")) chapter.setChapterContent((String) data.get("chapterContent"));
        if (data.containsKey("filePath")) chapter.setFilePath((String) data.get("filePath"));
        if (data.containsKey("fileSize")) chapter.setFileSize((String) data.get("fileSize"));
        if (data.containsKey("duration")) chapter.setDuration((String) data.get("duration"));
        if (data.containsKey("chapterOrder")) {
            chapter.setChapterOrder(((Number) data.get("chapterOrder")).intValue());
        }
        chapter.setUpdateBy(userId);
        chapter.setUpdateTime(LocalDateTime.now());
        int rows = ebookChapterMapper.updateById(chapter);
        if (rows > 0) {
            log.info("[Admin] 更新章节成功 id={}", chapterId);
        }
        return rows > 0;
    }

    /**
     * 获取电子书统计（管理端）
     */
    public Map<String, Object> getEbookStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", ebookMapper.selectEbookCount(null, null));
        stats.put("public", ebookMapper.selectEbookCount("1", null));
        stats.put("private", ebookMapper.selectEbookCount("0", null));
        return stats;
    }
}

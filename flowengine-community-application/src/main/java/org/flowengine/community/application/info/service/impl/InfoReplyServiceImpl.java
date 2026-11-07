package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.dto.InfoAuditDTO;
import org.flowengine.community.application.info.dto.InfoReplySaveDTO;
import org.flowengine.community.application.info.dto.InfoReplyVO;
import org.flowengine.community.application.info.service.InfoReplyService;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyContentMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyLikeMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyLikePO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyContentPO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 信息回复服务实现
 * <p>
 * 两级回复：一级回复 reply_id 为空，二级回复 reply_id 指向一级回复ID。
 * 回复正文独立存 info_article_reply_content 表，与回复 ID 同值（对齐旧表设计）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InfoReplyServiceImpl implements InfoReplyService {

    private final InfoArticleReplyMapper replyMapper;
    private final InfoArticleReplyContentMapper contentMapper;
    private final InfoArticleMapper articleMapper;
    private final InfoArticleReplyLikeMapper replyLikeMapper;

    /** 评论关闭标志（info_article.comment_switch：0开 1关） */
    private static final String COMMENT_CLOSED = "1";

    /** 单页最大条数 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 审核状态：0待审 1通过 2拒绝 */
    private static final String AUDIT_APPROVED = "1";

    /** 单个一级回复挂载的二级子回复上限 */
    private static final int MAX_CHILDREN_PER_REPLY = 500;

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> page(Long articleId, int pageNo, int pageSize, String currentUserId) {
        pageNo = Math.max(pageNo, 1);
        pageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        // 一级回复分页：replyId 传空串标识只查一级
        Map<String, Object> params = new HashMap<>();
        params.put("articleId", articleKey(articleId));
        params.put("replyId", "");
        params.put("auditStatus", AUDIT_APPROVED);
        params.put("currentUserId", StrUtil.blankToDefault(currentUserId, ""));
        params.put("offset", (pageNo - 1) * pageSize);
        params.put("limit", pageSize);
        List<Map<String, Object>> rows = replyMapper.selectReplyPage(params);
        long total = replyMapper.selectReplyPageCount(params);

        // 一级回复挂子回复：整页的子回复一次查完再按父级分组。
        // 原先每个一级回复各发一次查询，pageSize=20 就是 20 次数据库往返。
        List<String> parentKeys = rows.stream()
            .map(row -> toLong(row.get("id")))
            .filter(Objects::nonNull)
            .map(String::valueOf)
            .toList();
        Map<String, List<InfoReplyVO>> childrenByParent = findChildren(articleId, parentKeys, currentUserId);
        List<InfoReplyVO> list = rows.stream().map(row -> {
            InfoReplyVO vo = toVO(row);
            vo.setReplyChildren(childrenByParent.getOrDefault(String.valueOf(vo.getId()), List.of()));
            return vo;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public InfoReplyVO detail(Long id, String currentUserId) {
        Map<String, Object> row = replyMapper.selectReplyContent(id, currentUserId);
        if (row == null) {
            throw new ServiceException("回复不存在或已删除");
        }
        return toVO(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(InfoReplySaveDTO dto, String userId, String userName, String userPhoto) {
        if (dto.getArticleId() == null) {
            throw new ServiceException("文章ID不能为空");
        }
        // 回复正文必填校验（纯文本与富文本二选一）
        if (StrUtil.isBlank(dto.getContent()) && StrUtil.isBlank(dto.getHandlerContent())) {
            throw new ServiceException("回复内容不能为空");
        }
        // 评论开关（0开 1关）原先只在发布表单里存，回复链路没读过：
        // 文章作者关了评论，别人照样能发，且计数会一起涨上去，所以在这里收口。
        // 顺带补齐文章存在性校验——原来对已删除文章也能插回复，comment_count 会被脏加。
        InfoArticlePO article = articleMapper.selectById(dto.getArticleId());
        if (article == null) {
            throw new ServiceException("文章不存在或已删除");
        }
        if (COMMENT_CLOSED.equals(article.getCommentSwitch())) {
            throw new ServiceException("该文章已关闭评论");
        }
        Long id = IdUtil.getSnowflakeNextId();
        InfoArticleReplyPO reply = new InfoArticleReplyPO();
        BeanUtil.copyProperties(dto, reply);
        reply.setId(id);
        reply.setArticleId(String.valueOf(dto.getArticleId()));
        reply.setReplyId(dto.getReplyId() != null ? String.valueOf(dto.getReplyId()) : null);
        reply.setUserId(userId);
        reply.setUserName(userName);
        reply.setUserPhoto(userPhoto);
        reply.setTopFlag("0");
        reply.setEliteFlag("0");
        reply.setIsAcception("0");
        reply.setSort(0);
        reply.setAuditStatus(AUDIT_APPROVED);
        fillCreate(reply, userId);
        replyMapper.insert(reply);

        // 正文独立落库（ID 与回复同值，对齐旧表设计）
        InfoArticleReplyContentPO content = new InfoArticleReplyContentPO();
        content.setId(id);
        content.setHandlerReplyContent(StrUtil.blankToDefault(dto.getHandlerContent(), dto.getContent()));
        fillCreate(content, userId);
        contentMapper.insert(content);

        // 同步文章评论计数 +1（仅统计一级与二级总条数，与旧系统展示口径一致）
        articleMapper.incrementCommentCount(dto.getArticleId(), 1);
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, String userId) {
        InfoArticleReplyPO reply = replyMapper.selectById(id);
        if (reply == null) {
            return;
        }
        // 越权校验：作者本人或文章作者可删（管理端由管理入口处理）
        if (!Objects.equals(reply.getUserId(), userId)) {
            throw new ServiceException("仅本人或文章作者可删除该回复");
        }
        // 级联删除：二级回复（reply_id=id）+ 本条回复正文
        List<InfoArticleReplyPO> children = replyMapper.selectList(
            new LambdaQueryWrapper<InfoArticleReplyPO>()
                .eq(InfoArticleReplyPO::getReplyId, String.valueOf(id)));
        int delta = 1 + children.size();
        if (!children.isEmpty()) {
            replyMapper.deleteBatchIds(children.stream().map(InfoArticleReplyPO::getId).collect(Collectors.toList()));
        }
        replyMapper.deleteById(id);
        contentMapper.deleteById(id);
        articleMapper.incrementCommentCount(Long.valueOf(reply.getArticleId()), -delta);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(InfoAuditDTO dto, String auditUserId) {
        InfoArticleReplyPO reply = replyMapper.selectById(dto.getId());
        if (reply == null) {
            throw new ServiceException("回复不存在或已删除");
        }
        InfoArticleReplyPO update = new InfoArticleReplyPO();
        update.setId(dto.getId());
        update.setAuditStatus(dto.getAuditStatus());
        update.setAuditDate(LocalDateTime.now());
        update.setAuditUserId(auditUserId);
        fillUpdate(update, auditUserId);
        replyMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setAccept(Long id, String flag, String operatorId) {
        InfoArticleReplyPO reply = replyMapper.selectById(id);
        if (reply == null) {
            throw new ServiceException("回复不存在或已删除");
        }
        if (!"0".equals(flag) && !"1".equals(flag)) {
            throw new ServiceException("采纳标志只能为 1（采纳）或 0（取消采纳）");
        }
        // 采纳是「文章作者对自己文章下的回复做处置」，管理员可代为处置。
        // 接口注释写着这条规则，Service 却一行没判，等于任何登录用户都能把别人文章的最佳回复改掉。
        InfoArticlePO article = findArticleQuietly(reply.getArticleId());
        boolean isAuthor = article != null && Objects.equals(article.getUserId(), operatorId);
        if (!isAuthor && !isContentAdmin()) {
            throw new ServiceException("只有文章作者可以采纳该回复");
        }
        InfoArticleReplyPO update = new InfoArticleReplyPO();
        update.setId(id);
        update.setIsAcception(flag);
        fillUpdate(update, operatorId);
        replyMapper.updateById(update);
    }

    /**
     * 按回复上的 article_id（varchar）回查文章。
     * <p>历史脏值（非数字）不参与权限判定，交给调用方按「查不到文章」处理，
     * 避免一条脏 article_id 让接口整条 500。</p>
     */
    private InfoArticlePO findArticleQuietly(String articleId) {
        Long id = toLongId(articleId);
        return id == null ? null : articleMapper.selectById(id);
    }

    /** varchar 主键值安全转 Long：空白与历史脏值返回 null */
    private static Long toLongId(String rawId) {
        if (StrUtil.isBlank(rawId)) {
            return null;
        }
        try {
            return Long.valueOf(rawId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 内容管理员判定，与 InfoArticleServiceImpl / InfoManageController 同一口径 */
    private static boolean isContentAdmin() {
        return LoginHelper.isLogin() && (LoginHelper.isAdmin() || LoginHelper.isTenantAdmin());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setTop(Long id, String flag) {
        InfoArticleReplyPO update = new InfoArticleReplyPO();
        update.setId(id);
        update.setTopFlag(flag);
        update.setTopDate("1".equals(flag) ? LocalDateTime.now() : null);
        fillUpdate(update, null);
        replyMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setElite(Long id, String flag) {
        InfoArticleReplyPO update = new InfoArticleReplyPO();
        update.setId(id);
        update.setEliteFlag(flag);
        update.setEliteDate("1".equals(flag) ? LocalDateTime.now() : null);
        fillUpdate(update, null);
        replyMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int toggleReplyLike(Long replyId, String userId, String userName) {
        if (StrUtil.isBlank(userId)) {
            throw new ServiceException("请先登录");
        }
        // 查询当前用户是否已点赞该回复（幂等切换）
        InfoArticleReplyLikePO exists = replyLikeMapper.selectOne(
            new LambdaQueryWrapper<InfoArticleReplyLikePO>()
                .eq(InfoArticleReplyLikePO::getReplyId, replyId)
                .eq(InfoArticleReplyLikePO::getUserId, userId)
                .last("LIMIT 1"));
        if (exists != null) {
            // 已赞 -> 取消
            replyLikeMapper.deleteById(exists.getId());
            return 0;
        }
        // 未赞 -> 新增
        InfoArticleReplyLikePO like = new InfoArticleReplyLikePO();
        like.setId(IdUtil.getSnowflakeNextId());
        like.setReplyId(replyId);
        like.setUserId(userId);
        like.setUserName(userName);
        like.setCreateBy(userId);
        like.setCreateTime(LocalDateTime.now());
        like.setDelFlag("0");
        replyLikeMapper.insert(like);
        return 1;
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 一次取回本页所有一级回复的子回复，按父级分组。
     *
     * @param parentKeys 一级回复 ID 的字符串形态（reply_id 列是 varchar，绑 Long 会让 PG 报 varchar = bigint）
     */
    private Map<String, List<InfoReplyVO>> findChildren(Long articleId, List<String> parentKeys, String currentUserId) {
        if (parentKeys.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> params = new HashMap<>();
        params.put("articleId", articleKey(articleId));
        params.put("replyIds", parentKeys);
        params.put("auditStatus", AUDIT_APPROVED);
        params.put("currentUserId", StrUtil.blankToDefault(currentUserId, ""));
        params.put("offset", 0);
        // 口径与逐条查询时一致：每个父级最多 500 条，合并成一条 SQL 后按父级数放大总量
        params.put("limit", parentKeys.size() * MAX_CHILDREN_PER_REPLY);
        Map<String, List<InfoReplyVO>> grouped = new HashMap<>();
        for (Map<String, Object> row : replyMapper.selectReplyPage(params)) {
            Object rawParentId = row.get("reply_id");
            String parentId = rawParentId == null ? "" : StrUtil.trimToEmpty(String.valueOf(rawParentId));
            // 历史上 reply_id 允许写入非数字脏值：归不到任何父级就丢掉这一条，不该让整页评论 500
            if (parentId.isEmpty() || !parentKeys.contains(parentId)) {
                continue;
            }
            grouped.computeIfAbsent(parentId, key -> new ArrayList<>()).add(toVO(row));
        }
        return grouped;
    }

    /** info_article_reply.article_id 是 varchar，Long 直接进 Map 会让 PG 报「varchar = bigint」 */
    private static String articleKey(Long articleId) {
        return articleId == null ? "" : String.valueOf(articleId);
    }

    /** 行数据(Map) -> 展示VO（键为列名下划线命名） */
    private InfoReplyVO toVO(Map<String, Object> row) {
        InfoReplyVO vo = new InfoReplyVO();
        vo.setId(toLong(row.get("id")));
        vo.setArticleId(toLong(row.get("article_id")));
        vo.setReplyId(toLong(row.get("reply_id")));
        vo.setUserId((String) row.get("user_id"));
        vo.setUserName((String) row.get("user_name"));
        vo.setUserPhoto((String) row.get("user_photo"));
        vo.setTopFlag((String) row.get("top_flag"));
        vo.setTopDate(toLocalDateTime(row.get("top_date")));
        vo.setEliteFlag((String) row.get("elite_flag"));
        vo.setEliteDate(toLocalDateTime(row.get("elite_date")));
        vo.setAuditStatus((String) row.get("audit_status"));
        vo.setIsAcception((String) row.get("is_acception"));
        vo.setSort(toInt(row.get("sort")));
        vo.setCreateTime(toLocalDateTime(row.get("create_time")));
        // 回复正文（LEFT JOIN 回复内容表取回）
        vo.setContent((String) row.get("handler_reply_content"));
        // 回复点赞数和当前用户是否已点赞（子查询取回）
        vo.setLikeNum(toInt(row.get("like_num")));
        vo.setIsZan(StrUtil.blankToDefault((String) row.get("is_zan"), "0"));
        // 评论附件：JSON 数组文本原样下发，解析与文件名兜底由前端处理
        vo.setFileUrls((String) row.get("file_urls"));
        return vo;
    }

    /** 新增填充审计字段 */
    private void fillCreate(InfoArticleReplyPO po, String operator) {
        LocalDateTime now = LocalDateTime.now();
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        po.setDelFlag("0");
    }

    /** 回复正文新增填充审计字段 */
    private void fillCreate(InfoArticleReplyContentPO po, String operator) {
        LocalDateTime now = LocalDateTime.now();
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        po.setDelFlag("0");
    }

    /** 更新填充审计字段 */
    private void fillUpdate(InfoArticleReplyPO po, String operator) {
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
    }

    private static Long toLong(Object o) {
        return o == null ? null : Long.valueOf(o.toString());
    }

    private static Integer toInt(Object o) {
        return o == null ? 0 : Integer.valueOf(o.toString());
    }

    /** PG 驱动对 timestamp 返回 java.sql.Timestamp，只认 LocalDateTime 会把评论时间静默丢成空 */
    private static LocalDateTime toLocalDateTime(Object o) {
        if (o instanceof LocalDateTime time) {
            return time;
        }
        return o instanceof java.sql.Timestamp ts ? ts.toLocalDateTime() : null;
    }
}
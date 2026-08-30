package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoAuditDTO;
import org.flowengine.community.application.info.dto.InfoReplySaveDTO;
import org.flowengine.community.application.info.dto.InfoReplyVO;
import org.flowengine.community.application.info.service.InfoReplyService;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyContentMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyLikeMapper;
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

    /** 单页最大条数 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 审核状态：0待审 1通过 2拒绝 */
    private static final String AUDIT_APPROVED = "1";

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> page(Long articleId, int pageNo, int pageSize, String currentUserId) {
        pageNo = Math.max(pageNo, 1);
        pageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        // 一级回复分页：replyId 传空串标识只查一级
        Map<String, Object> params = new HashMap<>();
        params.put("articleId", articleId);
        params.put("replyId", "");
        params.put("auditStatus", AUDIT_APPROVED);
        params.put("currentUserId", StrUtil.blankToDefault(currentUserId, ""));
        params.put("offset", (pageNo - 1) * pageSize);
        params.put("limit", pageSize);
        List<Map<String, Object>> rows = replyMapper.selectReplyPage(params);
        long total = replyMapper.selectReplyPageCount(params);

        // 组装一级回复并批量挂载其二级子回复（回复量有限，直接全查避免深分页）
        List<InfoReplyVO> list = rows.stream().map(row -> {
            InfoReplyVO vo = toVO(row);
            vo.setReplyChildren(findChildren(articleId, vo.getId(), currentUserId));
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
        InfoArticleReplyPO update = new InfoArticleReplyPO();
        update.setId(id);
        update.setIsAcception(flag);
        fillUpdate(update, operatorId);
        replyMapper.updateById(update);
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

    /** 查询某一级回复的二级子回复（按创建时间正序） */
    private List<InfoReplyVO> findChildren(Long articleId, Long parentId, String currentUserId) {
        Map<String, Object> params = new HashMap<>();
        params.put("articleId", articleId);
        params.put("replyId", String.valueOf(parentId));
        params.put("auditStatus", AUDIT_APPROVED);
        params.put("currentUserId", StrUtil.blankToDefault(currentUserId, ""));
        params.put("offset", 0);
        params.put("limit", 500);
        List<Map<String, Object>> rows = replyMapper.selectReplyPage(params);
        return rows.stream().map(this::toVO).collect(Collectors.toList());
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

    private static LocalDateTime toLocalDateTime(Object o) {
        return o instanceof LocalDateTime ? (LocalDateTime) o : null;
    }
}
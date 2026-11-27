package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.enums.BountyStatus;
import org.flowengine.answer.domain.enums.QuestionStatus;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.answer.infrastructure.mapper.QaQuestionMapper;
import org.flowengine.answer.infrastructure.persistence.QaQuestionPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 问题仓储实现。
 * 20261126-chenweihua：update* 各自只 set 接口注释所列列，防整行覆盖冲掉并发计数增量；
 * incr* 走 setSql 原子自增（SET x = x + {0}，参数化占位）。
 *
 * <p>similarByTitle 按控制器裁决弃 similarity()（Windows PG 中文恒 0）：
 * 本类从 title 生成相邻双字 gram（去空白标点、去重、上限 8），Mapper XML 按 ILIKE 命中数排序。
 * gram 生成是实现细节，接口签名 similarByTitle(String,int) 不变。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class QuestionRepositoryImpl implements QuestionRepository {

    private final QaQuestionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** gram 上限：长标题只取前 8 个双字 gram，控制 OR 条件规模 */
    private static final int MAX_GRAMS = 8;

    @Override
    public QaQuestion selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<QaQuestionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public QaQuestion selectByIdForUpdate(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<QaQuestionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .last("FOR UPDATE");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<QaQuestion> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<QaQuestionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(QaQuestionPO::getId, ids)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public int insert(QaQuestion q) {
        QaQuestionPO po = toPO(q);
        int rows = mapper.insert(po);
        q.setId(po.getId());
        return rows;
    }

    @Override
    public int updateContent(QaQuestion q) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, q.getId())
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .set(QaQuestionPO::getTitle, q.getTitle())
                .set(QaQuestionPO::getContent, q.getContent())
                .set(QaQuestionPO::getContentText, q.getContentText())
                .set(QaQuestionPO::getCategoryId, q.getCategoryId())
                .set(QaQuestionPO::getUpdateBy, q.getUpdateBy())
                .set(QaQuestionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int updateAccepted(QaQuestion q) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, q.getId())
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .set(QaQuestionPO::getAcceptedAnswerId, q.getAcceptedAnswerId())
                .set(QaQuestionPO::getStatus, q.getStatus())
                .set(QaQuestionPO::getBountyStatus, q.getBountyStatus())
                .set(QaQuestionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int updateBounty(QaQuestion q) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, q.getId())
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                // 只允许 none→active 一次：并发 setBounty 时后到者影响 0 行，防双冻结
                .eq(QaQuestionPO::getBountyStatus, BountyStatus.NONE.getCode())
                .set(QaQuestionPO::getBountyPoints, q.getBountyPoints())
                .set(QaQuestionPO::getBountyStatus, q.getBountyStatus())
                .set(QaQuestionPO::getBountyDeadline, q.getBountyDeadline());
        return mapper.update(null, wrapper);
    }

    @Override
    public int closeById(Long id) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                // closed 幂等短路：重复关闭影响 0 行，调用方据此不重复走退还
                .ne(QaQuestionPO::getStatus, QuestionStatus.CLOSED.getCode())
                .set(QaQuestionPO::getStatus, QuestionStatus.CLOSED.getCode())
                .set(QaQuestionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .set(QaQuestionPO::getDelFlag, DELETED)
                .set(QaQuestionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int incrViewCount(Long id) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .setSql("view_count = view_count + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int incrAnswerCount(Long id, int delta) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .setSql("answer_count = answer_count + {0}", delta);
        return mapper.update(null, wrapper);
    }

    @Override
    public int incrLikeCount(Long id, int delta) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .setSql("like_count = like_count + {0}", delta);
        return mapper.update(null, wrapper);
    }

    @Override
    public int incrCollectCount(Long id, int delta) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .setSql("collect_count = collect_count + {0}", delta);
        return mapper.update(null, wrapper);
    }

    @Override
    public int markTop(Long id, String isTop) {
        LambdaUpdateWrapper<QaQuestionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionPO::getId, id)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .set(QaQuestionPO::getIsTop, isTop)
                .set(QaQuestionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<QaQuestion> page(String tab, Long categoryId, Long tagId, String keyword, String status,
                                       int pageNum, int pageSize) {
        // 关键词中的 % _ \ 是 LIKE 通配语法，转义后才交给 ILIKE，防语义篡改与全表扫
        String safeKeyword = keyword == null || keyword.isBlank() ? keyword : SqlLikeEscapes.escape(keyword);
        Page<QaQuestionPO> p = mapper.page(new Page<>(pageNum, Math.min(pageSize, 100)),
                tab, categoryId, tagId, safeKeyword, status);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<QaQuestion> similarByTitle(String title, int limit) {
        List<String> grams = titleGrams(title);
        if (grams.isEmpty() || limit <= 0) {
            return List.of();
        }
        // gram 取自用户标题，同样含通配字符可能，进 SQL 前统一转义
        List<String> safeGrams = grams.stream().map(SqlLikeEscapes::escape).toList();
        return mapper.similarByTitle(safeGrams, limit).stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult<QaQuestion> pageByAuthor(Long authorId, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaQuestionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(QaQuestionPO::getId, QaQuestionPO::getTitle, QaQuestionPO::getCategoryId,
                        QaQuestionPO::getAuthorId, QaQuestionPO::getStatus, QaQuestionPO::getViewCount,
                        QaQuestionPO::getAnswerCount, QaQuestionPO::getLikeCount, QaQuestionPO::getCollectCount,
                        QaQuestionPO::getBountyPoints, QaQuestionPO::getBountyStatus, QaQuestionPO::getBountyDeadline,
                        QaQuestionPO::getAcceptedAnswerId, QaQuestionPO::getIsTop, QaQuestionPO::getCreateTime)
                .eq(QaQuestionPO::getAuthorId, authorId)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED)
                .orderByDesc(QaQuestionPO::getCreateTime);
        Page<QaQuestionPO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<QaQuestion> selectExpiredBounties(LocalDateTime now, int limit) {
        return mapper.selectExpiredBounties(now, limit).stream().map(this::toDomain).toList();
    }

    @Override
    public int refundIfActive(Long id) {
        return mapper.refundIfActive(id);
    }

    @Override
    public int countByCategory(Long categoryId) {
        if (categoryId == null) {
            return 0;
        }
        LambdaQueryWrapper<QaQuestionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaQuestionPO::getCategoryId, categoryId)
                .eq(QaQuestionPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0 : count.intValue();
    }

    /**
     * 相邻双字 gram：剔除空白与标点（只留字母/数字，中文汉字属 Letter），
     * LinkedHashSet 去重保序，上限 {@value MAX_GRAMS} 个；净长 &lt; 2 返回空列表（不打库）。
     */
    private static List<String> titleGrams(String title) {
        if (title == null) {
            return List.of();
        }
        StringBuilder cleaned = new StringBuilder();
        for (int i = 0; i < title.length(); i++) {
            char c = title.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                cleaned.append(c);
            }
        }
        if (cleaned.length() < 2) {
            return List.of();
        }
        LinkedHashSet<String> grams = new LinkedHashSet<>();
        for (int i = 0; i + 2 <= cleaned.length() && grams.size() < MAX_GRAMS; i++) {
            grams.add(cleaned.substring(i, i + 2));
        }
        return List.copyOf(grams);
    }

    private QaQuestion toDomain(QaQuestionPO po) {
        if (po == null) {
            return null;
        }
        QaQuestion q = new QaQuestion();
        q.setId(po.getId());
        q.setTitle(po.getTitle());
        q.setContent(po.getContent());
        q.setContentText(po.getContentText());
        q.setCategoryId(po.getCategoryId());
        q.setAuthorId(po.getAuthorId());
        q.setStatus(po.getStatus());
        q.setViewCount(po.getViewCount());
        q.setAnswerCount(po.getAnswerCount());
        q.setLikeCount(po.getLikeCount());
        q.setCollectCount(po.getCollectCount());
        q.setBountyPoints(po.getBountyPoints());
        q.setBountyStatus(po.getBountyStatus());
        q.setBountyDeadline(po.getBountyDeadline());
        q.setAcceptedAnswerId(po.getAcceptedAnswerId());
        q.setIsTop(po.getIsTop());
        q.setAttachments(po.getAttachments());
        q.setTenantId(po.getTenantId());
        q.setDelFlag(po.getDelFlag());
        q.setCreateBy(po.getCreateBy());
        q.setCreateTime(po.getCreateTime());
        q.setUpdateBy(po.getUpdateBy());
        q.setUpdateTime(po.getUpdateTime());
        return q;
    }

    private QaQuestionPO toPO(QaQuestion q) {
        QaQuestionPO po = new QaQuestionPO();
        po.setId(q.getId());
        po.setTitle(q.getTitle());
        po.setContent(q.getContent());
        po.setContentText(q.getContentText());
        po.setCategoryId(q.getCategoryId());
        po.setAuthorId(q.getAuthorId());
        po.setStatus(q.getStatus());
        po.setViewCount(q.getViewCount());
        po.setAnswerCount(q.getAnswerCount());
        po.setLikeCount(q.getLikeCount());
        po.setCollectCount(q.getCollectCount());
        po.setBountyPoints(q.getBountyPoints());
        po.setBountyStatus(q.getBountyStatus());
        po.setBountyDeadline(q.getBountyDeadline());
        po.setAcceptedAnswerId(q.getAcceptedAnswerId());
        po.setIsTop(q.getIsTop());
        po.setAttachments(q.getAttachments());
        po.setTenantId(q.getTenantId());
        po.setDelFlag(q.getDelFlag());
        po.setCreateBy(q.getCreateBy());
        po.setCreateTime(q.getCreateTime());
        po.setUpdateBy(q.getUpdateBy());
        po.setUpdateTime(q.getUpdateTime());
        return po;
    }
}

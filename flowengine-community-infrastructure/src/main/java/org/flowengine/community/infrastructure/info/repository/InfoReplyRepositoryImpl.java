package org.flowengine.community.infrastructure.info.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleRef;
import org.flowengine.community.domain.model.info.aggregate.InfoReply;
import org.flowengine.community.domain.model.info.aggregate.InfoReplyContent;
import org.flowengine.community.domain.model.info.aggregate.InfoReplyLike;
import org.flowengine.community.domain.repository.info.InfoReplyRepository;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyContentMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyLikeMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyContentPO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyLikePO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 信息回复仓储实现。
 *
 * <p>原样迁入 InfoReplyServiceImpl 的 Mapper/PO 访问逻辑；字段、SQL、Wrapper 条件与日志口径不变。</p>
 */
@Repository
@RequiredArgsConstructor
public class InfoReplyRepositoryImpl implements InfoReplyRepository {

    private final InfoArticleReplyMapper replyMapper;
    private final InfoArticleReplyContentMapper contentMapper;
    private final InfoArticleMapper articleMapper;
    private final InfoArticleReplyLikeMapper replyLikeMapper;

    @Override
    public List<Map<String, Object>> selectReplyPage(Map<String, Object> params) {
        return replyMapper.selectReplyPage(params);
    }

    @Override
    public long selectReplyPageCount(Map<String, Object> params) {
        return replyMapper.selectReplyPageCount(params);
    }

    @Override
    public Map<String, Object> selectReplyContent(Long id, String currentUserId) {
        return replyMapper.selectReplyContent(id, currentUserId);
    }

    @Override
    public InfoArticleRef findArticleById(Long id) {
        InfoArticlePO po = articleMapper.selectById(id);
        if (po == null) {
            return null;
        }
        return InfoArticleRef.builder()
                .id(po.getId())
                .userId(po.getUserId())
                .commentSwitch(po.getCommentSwitch())
                .build();
    }

    @Override
    public void insertReply(InfoReply reply) {
        replyMapper.insert(toReplyPO(reply));
    }

    @Override
    public void insertReplyContent(InfoReplyContent content) {
        contentMapper.insert(toContentPO(content));
    }

    @Override
    public InfoReply findReplyById(Long id) {
        return toReplyDomain(replyMapper.selectById(id));
    }

    @Override
    public List<InfoReply> findChildrenByReplyId(String replyId) {
        return replyMapper.selectList(new LambdaQueryWrapper<InfoArticleReplyPO>()
                        .eq(InfoArticleReplyPO::getReplyId, replyId))
                .stream().map(this::toReplyDomain).toList();
    }

    @Override
    public void deleteReplyBatchIds(List<Long> ids) {
        replyMapper.deleteBatchIds(ids);
    }

    @Override
    public void deleteReplyById(Long id) {
        replyMapper.deleteById(id);
    }

    @Override
    public void deleteReplyContentById(Long id) {
        contentMapper.deleteById(id);
    }

    @Override
    public void incrementCommentCount(Long articleId, int delta) {
        articleMapper.incrementCommentCount(articleId, delta);
    }

    @Override
    public void updateReply(InfoReply reply) {
        replyMapper.updateById(toReplyPO(reply));
    }

    @Override
    public InfoReplyLike findReplyLike(Long replyId, String userId) {
        InfoArticleReplyLikePO po = replyLikeMapper.selectOne(new LambdaQueryWrapper<InfoArticleReplyLikePO>()
                .eq(InfoArticleReplyLikePO::getReplyId, replyId)
                .eq(InfoArticleReplyLikePO::getUserId, userId)
                .last("LIMIT 1"));
        if (po == null) {
            return null;
        }
        return InfoReplyLike.builder()
                .id(po.getId())
                .replyId(po.getReplyId())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .tenantCode(po.getTenantCode())
                .build();
    }

    @Override
    public void deleteReplyLikeById(Long id) {
        replyLikeMapper.deleteById(id);
    }

    @Override
    public void insertReplyLike(InfoReplyLike like) {
        InfoArticleReplyLikePO po = new InfoArticleReplyLikePO();
        po.setId(like.getId());
        po.setReplyId(like.getReplyId());
        po.setUserId(like.getUserId());
        po.setUserName(like.getUserName());
        po.setCreateBy(like.getCreateBy());
        po.setCreateTime(like.getCreateTime());
        po.setUpdateBy(like.getUpdateBy());
        po.setUpdateTime(like.getUpdateTime());
        po.setDelFlag(like.getDelFlag());
        po.setTenantCode(like.getTenantCode());
        replyLikeMapper.insert(po);
    }

    private InfoReply toReplyDomain(InfoArticleReplyPO po) {
        if (po == null) {
            return null;
        }
        return InfoReply.builder()
                .id(po.getId())
                .articleId(po.getArticleId())
                .replyId(po.getReplyId())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .userPhoto(po.getUserPhoto())
                .topFlag(po.getTopFlag())
                .topDate(po.getTopDate())
                .eliteFlag(po.getEliteFlag())
                .eliteDate(po.getEliteDate())
                .auditStatus(po.getAuditStatus())
                .auditDate(po.getAuditDate())
                .auditUserId(po.getAuditUserId())
                .isAcception(po.getIsAcception())
                .sort(po.getSort())
                .fileUrls(po.getFileUrls())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .tenantCode(po.getTenantCode())
                .build();
    }

    private InfoArticleReplyPO toReplyPO(InfoReply model) {
        InfoArticleReplyPO po = new InfoArticleReplyPO();
        po.setId(model.getId());
        po.setArticleId(model.getArticleId());
        po.setReplyId(model.getReplyId());
        po.setUserId(model.getUserId());
        po.setUserName(model.getUserName());
        po.setUserPhoto(model.getUserPhoto());
        po.setTopFlag(model.getTopFlag());
        po.setTopDate(model.getTopDate());
        po.setEliteFlag(model.getEliteFlag());
        po.setEliteDate(model.getEliteDate());
        po.setAuditStatus(model.getAuditStatus());
        po.setAuditDate(model.getAuditDate());
        po.setAuditUserId(model.getAuditUserId());
        po.setIsAcception(model.getIsAcception());
        po.setSort(model.getSort());
        po.setFileUrls(model.getFileUrls());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        po.setDelFlag(model.getDelFlag());
        po.setTenantCode(model.getTenantCode());
        return po;
    }

    private InfoArticleReplyContentPO toContentPO(InfoReplyContent model) {
        InfoArticleReplyContentPO po = new InfoArticleReplyContentPO();
        po.setId(model.getId());
        po.setHandlerReplyContent(model.getHandlerReplyContent());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        po.setDelFlag(model.getDelFlag());
        po.setTenantCode(model.getTenantCode());
        return po;
    }
}

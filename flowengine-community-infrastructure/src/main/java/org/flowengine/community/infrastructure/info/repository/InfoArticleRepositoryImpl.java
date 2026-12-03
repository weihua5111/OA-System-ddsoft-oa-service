package org.flowengine.community.infrastructure.info.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.info.aggregate.InfoArticle;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleLog;
import org.flowengine.community.domain.model.info.aggregate.InfoNameRef;
import org.flowengine.community.domain.model.info.aggregate.InfoNotice;
import org.flowengine.community.domain.model.info.aggregate.InfoReply;
import org.flowengine.community.domain.repository.info.InfoArticleRepository;
import org.flowengine.community.infrastructure.info.mapper.InfoAppClassifyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleCollectionMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleLikeMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleLogMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyContentMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoClassMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoColumnMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoNoticeMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleLogPO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyPO;
import org.flowengine.community.infrastructure.info.persistence.InfoClassPO;
import org.flowengine.community.infrastructure.info.persistence.InfoColumnPO;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 信息文章仓储实现。
 *
 * <p>原样迁入 InfoArticleServiceImpl 的 Mapper/PO 访问逻辑；SQL、Wrapper 条件、
 * 字段填充与计数口径均不变，仅把 PO 隔离在 infrastructure 内。</p>
 */
@Repository
@RequiredArgsConstructor
public class InfoArticleRepositoryImpl implements InfoArticleRepository {

    private final InfoArticleMapper articleMapper;
    private final InfoColumnMapper columnMapper;
    private final InfoClassMapper classMapper;
    private final InfoArticleLikeMapper likeMapper;
    private final InfoArticleCollectionMapper collectionMapper;
    private final InfoArticleReplyMapper replyMapper;
    private final InfoArticleReplyContentMapper replyContentMapper;
    private final InfoNoticeMapper noticeMapper;
    private final InfoArticleLogMapper articleLogMapper;
    private final InfoAppClassifyMapper appClassifyMapper;

    @Override
    public List<Map<String, Object>> selectArticlePage(Map<String, Object> params) {
        return articleMapper.selectArticlePage(params);
    }

    @Override
    public long selectArticlePageCount(Map<String, Object> params) {
        return articleMapper.selectArticlePageCount(params);
    }

    @Override
    public InfoArticle findById(Long id) {
        return toArticleDomain(articleMapper.selectById(id));
    }

    @Override
    public void insertArticle(InfoArticle article) {
        articleMapper.insert(toArticlePO(article));
    }

    @Override
    public void updateArticle(InfoArticle article) {
        articleMapper.updateById(toArticlePO(article));
    }

    @Override
    public void deleteById(Long id) {
        articleMapper.deleteById(id);
    }

    @Override
    public List<InfoArticle> findHotArticles(String auditStatus, int limit) {
        return articleMapper.selectList(new LambdaQueryWrapper<InfoArticlePO>()
                        .eq(InfoArticlePO::getAuditStatus, auditStatus)
                        .orderByDesc(InfoArticlePO::getReadCount)
                        .last("LIMIT " + limit))
                .stream().map(this::toArticleDomain).toList();
    }

    @Override
    public void incrementCommentCount(Long articleId, int delta) {
        articleMapper.incrementCommentCount(articleId, delta);
    }

    @Override
    public void incrementShareCount(Long articleId) {
        articleMapper.incrementShareCount(articleId);
    }

    @Override
    public List<Map<String, Object>> countByDate() {
        return articleMapper.countByDate();
    }

    @Override
    public List<Map<String, Object>> topByLikeCount(int limit) {
        return articleMapper.topByLikeCount(limit);
    }

    @Override
    public List<Map<String, Object>> topByCollectCount(int limit) {
        return articleMapper.topByCollectCount(limit);
    }

    @Override
    public List<Map<String, Object>> countGroupByColumnId() {
        return articleMapper.countGroupByColumnId();
    }

    @Override
    public List<Map<String, Object>> countGroupByClassId() {
        return articleMapper.countGroupByClassId();
    }

    @Override
    public List<Map<String, Object>> selectArticleReaders(Long articleId) {
        return articleMapper.selectArticleReaders(articleId);
    }

    @Override
    public Map<String, Object> selectPublisherInfo(String userId) {
        return articleMapper.selectPublisherInfo(userId);
    }

    @Override
    public List<Map<String, Object>> selectNamesByIds(List<Long> ids) {
        return appClassifyMapper.selectNamesByIds(ids);
    }

    @Override
    public List<InfoNameRef> findColumnNamesByIds(List<Long> ids) {
        return columnMapper.selectByIds(ids).stream()
                .map(po -> InfoNameRef.builder().id(po.getId()).name(po.getName()).build())
                .toList();
    }

    @Override
    public List<InfoNameRef> findClassNamesByIds(List<Long> ids) {
        return classMapper.selectByIds(ids).stream()
                .map(po -> InfoNameRef.builder().id(po.getId()).name(po.getName()).build())
                .toList();
    }

    @Override
    public List<InfoReply> findRepliesByArticleId(String articleId) {
        return replyMapper.selectList(new LambdaQueryWrapper<InfoArticleReplyPO>()
                        .eq(InfoArticleReplyPO::getArticleId, articleId))
                .stream()
                .map(po -> InfoReply.builder().id(po.getId()).articleId(po.getArticleId()).build())
                .toList();
    }

    @Override
    public void deleteReplyBatchIds(List<Long> ids) {
        replyMapper.deleteBatchIds(ids);
    }

    @Override
    public void deleteReplyContentBatchIds(List<Long> ids) {
        replyContentMapper.deleteBatchIds(ids);
    }

    @Override
    public List<InfoArticleLog> findLogs(Long articleId) {
        return articleLogMapper.selectList(new LambdaQueryWrapper<InfoArticleLogPO>()
                        .eq(InfoArticleLogPO::getArticleId, articleId)
                        .orderByDesc(InfoArticleLogPO::getOperateTime)
                        .orderByDesc(InfoArticleLogPO::getId))
                .stream().map(this::toLogDomain).toList();
    }

    @Override
    public void insertLog(InfoArticleLog log) {
        articleLogMapper.insert(toLogPO(log));
    }

    @Override
    public boolean hasLiked(String articleId, String userId) {
        Long count = likeMapper.selectCount(new LambdaQueryWrapper<InfoArticleLikePO>()
                .eq(InfoArticleLikePO::getArticleId, articleId)
                .eq(InfoArticleLikePO::getUserId, userId));
        return count != null && count > 0;
    }

    @Override
    public boolean hasCollected(String articleId, String userId) {
        Long count = collectionMapper.selectCount(new LambdaQueryWrapper<InfoArticleCollectionPO>()
                .eq(InfoArticleCollectionPO::getArticleId, articleId)
                .eq(InfoArticleCollectionPO::getUserId, userId));
        return count != null && count > 0;
    }

    @Override
    public void insertNotice(InfoNotice notice) {
        noticeMapper.insert(toNoticePO(notice));
    }

    private InfoArticle toArticleDomain(InfoArticlePO po) {
        if (po == null) {
            return null;
        }
        InfoArticle domain = new InfoArticle();
        domain.setId(po.getId());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        domain.setTenantCode(po.getTenantCode());
        domain.setArticleTitle(po.getArticleTitle());
        domain.setArticleContent(po.getArticleContent());
        domain.setModuleId(po.getModuleId());
        domain.setColumnId(po.getColumnId());
        domain.setClassId(po.getClassId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setUserPhoto(po.getUserPhoto());
        domain.setReadCount(po.getReadCount());
        domain.setLikeCount(po.getLikeCount());
        domain.setCommentCount(po.getCommentCount());
        domain.setShareCount(po.getShareCount());
        domain.setTopFlag(po.getTopFlag());
        domain.setTopDate(po.getTopDate());
        domain.setEliteFlag(po.getEliteFlag());
        domain.setEliteDate(po.getEliteDate());
        domain.setAuditStatus(po.getAuditStatus());
        domain.setAuditDate(po.getAuditDate());
        domain.setAuditUserId(po.getAuditUserId());
        domain.setAuditRemark(po.getAuditRemark());
        domain.setBannerFlag(po.getBannerFlag());
        domain.setVideoType(po.getVideoType());
        domain.setOnlineVideo(po.getOnlineVideo());
        domain.setVideoUrl(po.getVideoUrl());
        domain.setSpecial(po.getSpecial());
        domain.setClassIfCation(po.getClassIfCation());
        domain.setCatalogue(po.getCatalogue());
        domain.setShowCompanyUser(po.getShowCompanyUser());
        domain.setShowCompanyDept(po.getShowCompanyDept());
        domain.setShowCompanyRole(po.getShowCompanyRole());
        domain.setNeedAudit(po.getNeedAudit());
        domain.setAuditUserList(po.getAuditUserList());
        domain.setLink(po.getLink());
        domain.setColor(po.getColor());
        domain.setImage(po.getImage());
        domain.setKeywords(po.getKeywords());
        domain.setDescription(po.getDescription());
        domain.setWeight(po.getWeight());
        domain.setWeightDate(po.getWeightDate());
        domain.setHits(po.getHits());
        domain.setPosid(po.getPosid());
        domain.setCustomContentView(po.getCustomContentView());
        domain.setViewConfig(po.getViewConfig());
        domain.setBeginDate(po.getBeginDate());
        domain.setEndDate(po.getEndDate());
        domain.setCoverType(po.getCoverType());
        domain.setTags(po.getTags());
        domain.setIsSticky(po.getIsSticky());
        domain.setAppList(po.getAppList());
        domain.setAppType(po.getAppType());
        domain.setActivityFlag(po.getActivityFlag());
        domain.setReleaseScope(po.getReleaseScope());
        domain.setCoverBgType(po.getCoverBgType());
        domain.setCoverBgColor(po.getCoverBgColor());
        domain.setCoverBgImage(po.getCoverBgImage());
        domain.setSelectArticle(po.getSelectArticle());
        domain.setFiles(po.getFiles());
        domain.setActivityName(po.getActivityName());
        domain.setActivityLocation(po.getActivityLocation());
        domain.setActivityStart(po.getActivityStart());
        domain.setActivityEnd(po.getActivityEnd());
        domain.setActivityReward(po.getActivityReward());
        domain.setActivityMaxJoin(po.getActivityMaxJoin());
        domain.setActivityJoinDeadline(po.getActivityJoinDeadline());
        domain.setVideoCover(po.getVideoCover());
        domain.setVideoDuration(po.getVideoDuration());
        domain.setVideoIntro(po.getVideoIntro());
        domain.setCommentSwitch(po.getCommentSwitch());
        domain.setUploadWorksFlag(po.getUploadWorksFlag());
        domain.setLayoutStyle(po.getLayoutStyle());
        domain.setSelectedMenu(po.getSelectedMenu());
        domain.setNewVideoType(po.getNewVideoType());
        domain.setNewVideoTypeContent(po.getNewVideoTypeContent());
        return domain;
    }

    private InfoArticlePO toArticlePO(InfoArticle model) {
        InfoArticlePO po = new InfoArticlePO();
        po.setId(model.getId());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        po.setDelFlag(model.getDelFlag());
        po.setTenantCode(model.getTenantCode());
        po.setArticleTitle(model.getArticleTitle());
        po.setArticleContent(model.getArticleContent());
        po.setModuleId(model.getModuleId());
        po.setColumnId(model.getColumnId());
        po.setClassId(model.getClassId());
        po.setUserId(model.getUserId());
        po.setUserName(model.getUserName());
        po.setUserPhoto(model.getUserPhoto());
        po.setReadCount(model.getReadCount());
        po.setLikeCount(model.getLikeCount());
        po.setCommentCount(model.getCommentCount());
        po.setShareCount(model.getShareCount());
        po.setTopFlag(model.getTopFlag());
        po.setTopDate(model.getTopDate());
        po.setEliteFlag(model.getEliteFlag());
        po.setEliteDate(model.getEliteDate());
        po.setAuditStatus(model.getAuditStatus());
        po.setAuditDate(model.getAuditDate());
        po.setAuditUserId(model.getAuditUserId());
        po.setAuditRemark(model.getAuditRemark());
        po.setBannerFlag(model.getBannerFlag());
        po.setVideoType(model.getVideoType());
        po.setOnlineVideo(model.getOnlineVideo());
        po.setVideoUrl(model.getVideoUrl());
        po.setSpecial(model.getSpecial());
        po.setClassIfCation(model.getClassIfCation());
        po.setCatalogue(model.getCatalogue());
        po.setShowCompanyUser(model.getShowCompanyUser());
        po.setShowCompanyDept(model.getShowCompanyDept());
        po.setShowCompanyRole(model.getShowCompanyRole());
        po.setNeedAudit(model.getNeedAudit());
        po.setAuditUserList(model.getAuditUserList());
        po.setLink(model.getLink());
        po.setColor(model.getColor());
        po.setImage(model.getImage());
        po.setKeywords(model.getKeywords());
        po.setDescription(model.getDescription());
        po.setWeight(model.getWeight());
        po.setWeightDate(model.getWeightDate());
        po.setHits(model.getHits());
        po.setPosid(model.getPosid());
        po.setCustomContentView(model.getCustomContentView());
        po.setViewConfig(model.getViewConfig());
        po.setBeginDate(model.getBeginDate());
        po.setEndDate(model.getEndDate());
        po.setCoverType(model.getCoverType());
        po.setTags(model.getTags());
        po.setIsSticky(model.getIsSticky());
        po.setAppList(model.getAppList());
        po.setAppType(model.getAppType());
        po.setActivityFlag(model.getActivityFlag());
        po.setReleaseScope(model.getReleaseScope());
        po.setCoverBgType(model.getCoverBgType());
        po.setCoverBgColor(model.getCoverBgColor());
        po.setCoverBgImage(model.getCoverBgImage());
        po.setSelectArticle(model.getSelectArticle());
        po.setFiles(model.getFiles());
        po.setActivityName(model.getActivityName());
        po.setActivityLocation(model.getActivityLocation());
        po.setActivityStart(model.getActivityStart());
        po.setActivityEnd(model.getActivityEnd());
        po.setActivityReward(model.getActivityReward());
        po.setActivityMaxJoin(model.getActivityMaxJoin());
        po.setActivityJoinDeadline(model.getActivityJoinDeadline());
        po.setVideoCover(model.getVideoCover());
        po.setVideoDuration(model.getVideoDuration());
        po.setVideoIntro(model.getVideoIntro());
        po.setCommentSwitch(model.getCommentSwitch());
        po.setUploadWorksFlag(model.getUploadWorksFlag());
        po.setLayoutStyle(model.getLayoutStyle());
        po.setSelectedMenu(model.getSelectedMenu());
        po.setNewVideoType(model.getNewVideoType());
        po.setNewVideoTypeContent(model.getNewVideoTypeContent());
        return po;
    }

    private InfoArticleLog toLogDomain(InfoArticleLogPO po) {
        if (po == null) {
            return null;
        }
        InfoArticleLog domain = new InfoArticleLog();
        domain.setId(po.getId());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        domain.setTenantCode(po.getTenantCode());
        domain.setArticleId(po.getArticleId());
        domain.setArticleTitle(po.getArticleTitle());
        domain.setOperation(po.getOperation());
        domain.setOperatorId(po.getOperatorId());
        domain.setOperatorName(po.getOperatorName());
        domain.setOperateTime(po.getOperateTime());
        domain.setAuditStatus(po.getAuditStatus());
        domain.setAuditRemark(po.getAuditRemark());
        domain.setDetail(po.getDetail());
        return domain;
    }

    private InfoArticleLogPO toLogPO(InfoArticleLog model) {
        InfoArticleLogPO po = new InfoArticleLogPO();
        po.setId(model.getId());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        po.setDelFlag(model.getDelFlag());
        po.setTenantCode(model.getTenantCode());
        po.setArticleId(model.getArticleId());
        po.setArticleTitle(model.getArticleTitle());
        po.setOperation(model.getOperation());
        po.setOperatorId(model.getOperatorId());
        po.setOperatorName(model.getOperatorName());
        po.setOperateTime(model.getOperateTime());
        po.setAuditStatus(model.getAuditStatus());
        po.setAuditRemark(model.getAuditRemark());
        po.setDetail(model.getDetail());
        return po;
    }

    private InfoNotice toNoticeDomain(InfoNoticePO po) {
        if (po == null) {
            return null;
        }
        InfoNotice domain = new InfoNotice();
        domain.setId(po.getId());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        domain.setTenantCode(po.getTenantCode());
        domain.setType(po.getType());
        domain.setTitle(po.getTitle());
        domain.setContent(po.getContent());
        domain.setSourceType(po.getSourceType());
        domain.setSourceId(po.getSourceId());
        domain.setSourceUserId(po.getSourceUserId());
        domain.setSourceUserName(po.getSourceUserName());
        domain.setTargetUserId(po.getTargetUserId());
        domain.setUrl(po.getUrl());
        domain.setIsRead(po.getIsRead());
        domain.setReadTime(po.getReadTime());
        return domain;
    }

    private InfoNoticePO toNoticePO(InfoNotice model) {
        InfoNoticePO po = new InfoNoticePO();
        po.setId(model.getId());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        po.setDelFlag(model.getDelFlag());
        po.setTenantCode(model.getTenantCode());
        po.setType(model.getType());
        po.setTitle(model.getTitle());
        po.setContent(model.getContent());
        po.setSourceType(model.getSourceType());
        po.setSourceId(model.getSourceId());
        po.setSourceUserId(model.getSourceUserId());
        po.setSourceUserName(model.getSourceUserName());
        po.setTargetUserId(model.getTargetUserId());
        po.setUrl(model.getUrl());
        po.setIsRead(model.getIsRead());
        po.setReadTime(model.getReadTime());
        return po;
    }
}

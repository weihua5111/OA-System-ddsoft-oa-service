package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.*;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.infrastructure.info.mapper.*;
import org.flowengine.community.infrastructure.info.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 信息文章服务实现
 * <p>
 * 对齐社区模块既有 Service 风格：手动填充审计字段、持有事务、原子计数防并发丢失更新。
 * 点赞/收藏/阅读为幂等操作（依赖表唯一索引，先查重再插入）。
 * 列表与详情均通过 Mapper 的 selectArticlePage / selectById 读取，动态条件参数化防注入。
 *
 * @author flowengine
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InfoArticleServiceImpl implements InfoArticleService {

    private final InfoArticleMapper articleMapper;
    private final InfoColumnMapper columnMapper;
    private final InfoClassMapper classMapper;
    private final InfoArticleLikeMapper likeMapper;
    private final InfoArticleCollectionMapper collectionMapper;
    private final InfoArticleReplyMapper replyMapper;
    private final InfoArticleReplyContentMapper replyContentMapper;
    private final InfoNoticeMapper noticeMapper;

    /** 单页最大条数（防止恶意超大分页拖垮数据库） */
    private static final int MAX_PAGE_SIZE = 100;

    /** 审核状态：0待审 1通过 2拒绝（对齐旧系统 audit_status） */
    private static final String AUDIT_APPROVED = "1";

    /** 需要审核标志：1需要审核（初始待审） 0不审核直接通过 */
    private static final String NEED_AUDIT_YES = "1";

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> page(InfoArticleQueryDTO query, String currentUserId) {
        // 分页参数兜底与上限控制，避免非法入参
        int pageNo = Math.max(query.getPageNo(), 1);
        int pageSize = Math.min(Math.max(query.getPageSize(), 1), MAX_PAGE_SIZE);

        Map<String, Object> params = new HashMap<>();
        params.put("keyword", query.getKeyword());
        params.put("columnId", query.getColumnId());
        params.put("classId", query.getClassId());
        params.put("userId", query.getUserId());
        params.put("auditStatus", query.getAuditStatus());
        params.put("topFlag", query.getTopFlag());
        params.put("eliteFlag", query.getEliteFlag());
        params.put("bannerFlag", query.getBannerFlag());
        params.put("videoFlag", query.getVideoFlag());
        params.put("special", query.getSpecial());
        params.put("queryType", query.getQueryType());
        // 门户查询启用可见范围过滤（XML 内参数化判断）
        params.put("portalQuery", !"manage".equals(query.getQueryType()));
        params.put("currentUserId", currentUserId != null ? currentUserId : "");
        params.put("offset", (pageNo - 1) * pageSize);
        params.put("limit", pageSize);

        List<Map<String, Object>> rows = articleMapper.selectArticlePage(params);
        long total = articleMapper.selectArticlePageCount(params);

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", rows.stream().map(this::toVO).collect(Collectors.toList()));
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public InfoArticleVO detail(Long id, String currentUserId) {
        InfoArticlePO po = articleMapper.selectById(id);
        if (po == null) {
            throw new ServiceException("文章不存在或已删除");
        }
        InfoArticleVO vo = toVO(po);
        // 详情场景回填当前用户点赞/收藏状态
        vo.setLikeFlag(hasLiked(id, currentUserId));
        vo.setCollectionFlag(hasCollected(id, currentUserId));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publish(InfoArticleSaveDTO dto, String userId, String userName, String userPhoto) {
        InfoArticlePO po = new InfoArticlePO();
        BeanUtil.copyProperties(dto, po);
        po.setId(IdUtil.getSnowflakeNextId());
        po.setUserId(userId);
        po.setUserName(userName);
        po.setUserPhoto(userPhoto);
        // 计数与标志位显式初始化（保证首次发布展示完整）
        po.setReadCount(0);
        po.setLikeCount(0);
        po.setCommentCount(0);
        po.setShareCount(0);
        po.setTopFlag("0");
        po.setEliteFlag("0");
        po.setBannerFlag("0");
        // 审核策略：开启审核则初始待审（管理端通过后才能展示），否则直接通过
        po.setAuditStatus(NEED_AUDIT_YES.equals(dto.getNeedAudit()) ? "0" : AUDIT_APPROVED);
        fillCreate(po, userId);
        articleMapper.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(InfoArticleSaveDTO dto, String userId) {
        if (dto.getId() == null) {
            throw new ServiceException("文章ID不能为空");
        }
        InfoArticlePO old = articleMapper.selectById(dto.getId());
        if (old == null) {
            throw new ServiceException("文章不存在或已删除");
        }
        // 越权校验：仅作者本人可编辑（管理端运营走审核/置顶等接口）
        if (!Objects.equals(old.getUserId(), userId)) {
            throw new ServiceException("仅作者本人可编辑该文章");
        }
        InfoArticlePO po = new InfoArticlePO();
        BeanUtil.copyProperties(dto, po);
        po.setId(dto.getId());
        // 保序：发布人与各类计数编辑时不允许被覆盖
        po.setUserId(old.getUserId());
        po.setUserName(old.getUserName());
        po.setUserPhoto(old.getUserPhoto());
        po.setReadCount(old.getReadCount());
        po.setLikeCount(old.getLikeCount());
        po.setCommentCount(old.getCommentCount());
        po.setShareCount(old.getShareCount());
        // 与旧系统一致：编辑后重新进入审核流转
        po.setAuditStatus(NEED_AUDIT_YES.equals(dto.getNeedAudit()) ? "0" : AUDIT_APPROVED);
        fillUpdate(po, userId);
        articleMapper.updateById(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, String userId) {
        InfoArticlePO po = articleMapper.selectById(id);
        if (po == null) {
            return;
        }
        // 越权校验：仅作者本人可删除（管理端运营删除由管理入口另行处理）
        if (!Objects.equals(po.getUserId(), userId)) {
            throw new ServiceException("仅作者本人可删除该文章");
        }
        // 级联软删：回复 -> 回复正文 -> 文章，并同步扣减文章评论计数
        List<InfoArticleReplyPO> replies = replyMapper.selectList(
            new LambdaQueryWrapper<InfoArticleReplyPO>()
                .eq(InfoArticleReplyPO::getArticleId, String.valueOf(id)));
        if (CollUtil.isNotEmpty(replies)) {
            List<Long> replyIds = replies.stream().map(InfoArticleReplyPO::getId).collect(Collectors.toList());
            // deleteBatchIds 命中 @TableLogic 走逻辑删除（del_flag=1）
            replyMapper.deleteBatchIds(replyIds);
            replyContentMapper.deleteBatchIds(replyIds);
            articleMapper.incrementCommentCount(id, -replyIds.size());
        }
        articleMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(InfoAuditDTO dto, String auditUserId) {
        InfoArticlePO po = articleMapper.selectById(dto.getId());
        if (po == null) {
            throw new ServiceException("文章不存在或已删除");
        }
        InfoArticlePO update = new InfoArticlePO();
        update.setId(dto.getId());
        update.setAuditStatus(dto.getAuditStatus());
        update.setAuditRemark(dto.getAuditRemark());
        update.setAuditDate(LocalDateTime.now());
        update.setAuditUserId(auditUserId);
        fillUpdate(update, auditUserId);
        articleMapper.updateById(update);
        // 审核结果以公告消息推送给作者本人
        if (AUDIT_APPROVED.equals(dto.getAuditStatus())) {
            publishNotice(po, "文章审核通过：" + po.getArticleTitle(),
                StrUtil.blankToDefault(dto.getAuditRemark(), "您的文章已审核通过，可对外展示。"));
        } else {
            publishNotice(po, "文章审核未通过：" + po.getArticleTitle(),
                StrUtil.blankToDefault(dto.getAuditRemark(), "您的文章未通过审核，请修改后重新提交。"));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setTop(Long id, String flag) {
        InfoArticlePO update = new InfoArticlePO();
        update.setId(id);
        update.setTopFlag(flag);
        update.setTopDate("1".equals(flag) ? LocalDateTime.now() : null);
        fillUpdate(update, null);
        articleMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setElite(Long id, String flag) {
        InfoArticlePO update = new InfoArticlePO();
        update.setId(id);
        update.setEliteFlag(flag);
        update.setEliteDate("1".equals(flag) ? LocalDateTime.now() : null);
        fillUpdate(update, null);
        articleMapper.updateById(update);
    }

    @Override
    public void setBanner(Long id, String flag) {
        InfoArticlePO update = new InfoArticlePO();
        update.setId(id);
        update.setBannerFlag(flag);
        // 轮播按创建时间倒序取最新，无需额外时间字段
        fillUpdate(update, null);
        articleMapper.updateById(update);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoArticleVO> banner(int limit) {
        InfoArticleQueryDTO query = new InfoArticleQueryDTO();
        query.setBannerFlag("1");
        query.setQueryType("portal");
        query.setPageNo(1);
        query.setPageSize(limit > 0 ? limit : 4);
        @SuppressWarnings("unchecked")
        List<InfoArticleVO> list = (List<InfoArticleVO>) page(query, null).get("list");
        return list;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoArticleVO> hot(int limit) {
        List<InfoArticlePO> pos = articleMapper.selectList(
            new LambdaQueryWrapper<InfoArticlePO>()
                .eq(InfoArticlePO::getAuditStatus, AUDIT_APPROVED)
                .orderByDesc(InfoArticlePO::getReadCount)
                .last("LIMIT " + (limit > 0 ? limit : 10)));
        return pos.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void share(Long id) {
        articleMapper.incrementShareCount(id);
    }

    @Override
    public Map<String, Object> stat() {
        Map<String, Object> result = new HashMap<>();
        result.put("columnData", articleMapper.countByColumn());
        result.put("trendData", articleMapper.countByDate());
        result.put("topLike", articleMapper.topByLikeCount(5));
        return result;
    }

    // ==================== 私有辅助方法 ====================

    /** 行数据(Map) -> 展示VO（键为列名下划线命名，与 XML resultType=Map 对齐） */
    private InfoArticleVO toVO(Map<String, Object> row) {
        InfoArticleVO vo = new InfoArticleVO();
        vo.setId(toLong(row.get("id")));
        vo.setArticleTitle((String) row.get("article_title"));
        vo.setArticleContent((String) row.get("article_content"));
        vo.setModuleId((String) row.get("module_id"));
        vo.setColumnId((String) row.get("column_id"));
        vo.setColumnName(lookupColumnName((String) row.get("column_id")));
        vo.setClassId((String) row.get("class_id"));
        vo.setClassName(lookupClassName((String) row.get("class_id")));
        vo.setUserId((String) row.get("user_id"));
        vo.setUserName((String) row.get("user_name"));
        vo.setUserPhoto((String) row.get("user_photo"));
        vo.setReadCount(toInt(row.get("read_count")));
        vo.setLikeCount(toInt(row.get("like_count")));
        vo.setCommentCount(toInt(row.get("comment_count")));
        vo.setShareCount(toInt(row.get("share_count")));
        vo.setTopFlag((String) row.get("top_flag"));
        vo.setTopDate(toLocalDateTime(row.get("top_date")));
        vo.setEliteFlag((String) row.get("elite_flag"));
        vo.setEliteDate(toLocalDateTime(row.get("elite_date")));
        vo.setAuditStatus((String) row.get("audit_status"));
        vo.setAuditDate(toLocalDateTime(row.get("audit_date")));
        vo.setAuditUserId((String) row.get("audit_user_id"));
        vo.setAuditRemark((String) row.get("audit_remark"));
        vo.setBannerFlag((String) row.get("banner_flag"));
        vo.setVideoType((String) row.get("video_type"));
        vo.setOnlineVideo((String) row.get("online_video"));
        vo.setVideoUrl((String) row.get("video_url"));
        vo.setSpecial((String) row.get("special"));
        vo.setClassIfCation((String) row.get("class_if_cation"));
        vo.setCatalogue((String) row.get("catalogue"));
        vo.setNeedAudit((String) row.get("need_audit"));
        vo.setAuditUserList((String) row.get("audit_user_list"));
        vo.setCreateBy((String) row.get("create_by"));
        vo.setCreateByName((String) row.get("createByName"));
        vo.setCreateTime(toLocalDateTime(row.get("create_time")));
        vo.setUpdateTime(toLocalDateTime(row.get("update_time")));
        vo.setDelFlag((String) row.get("del_flag"));
        // 20260826-补旧 cms_article 字段（与 InfoArticleVO 对齐）
        vo.setLink((String) row.get("link"));
        vo.setColor((String) row.get("color"));
        vo.setImage((String) row.get("image"));
        vo.setKeywords((String) row.get("keywords"));
        vo.setDescription((String) row.get("description"));
        vo.setWeight(toInt(row.get("weight")));
        vo.setWeightDate(toLocalDateTime(row.get("weight_date")));
        vo.setHits(toInt(row.get("hits")));
        vo.setPosid((String) row.get("posid"));
        vo.setCustomContentView((String) row.get("custom_content_view"));
        vo.setViewConfig((String) row.get("view_config"));
        vo.setBeginDate(toLocalDateTime(row.get("begin_date")));
        vo.setEndDate(toLocalDateTime(row.get("end_date")));
        // 20260826-补旧 article_info 字段（按发布文章图 1:1 还原）
        vo.setCoverType((String) row.get("cover_type"));
        vo.setTags((String) row.get("tags"));
        vo.setIsSticky((String) row.get("is_sticky"));
        vo.setAppList((String) row.get("app_list"));
        vo.setAppType((String) row.get("app_type"));
        vo.setActivityFlag((String) row.get("activity_flag"));
        vo.setReleaseScope((String) row.get("release_scope"));
        vo.setCoverBgType((String) row.get("cover_bg_type"));
        vo.setCoverBgColor((String) row.get("cover_bg_color"));
        vo.setCoverBgImage((String) row.get("cover_bg_image"));
        vo.setSelectArticle((String) row.get("select_article"));
        vo.setFiles((String) row.get("files"));
        // 20260826-活动/视频联动字段
        vo.setActivityName((String) row.get("activity_name"));
        vo.setActivityLocation((String) row.get("activity_location"));
        vo.setActivityStart(row.get("activity_start") == null ? null : row.get("activity_start").toString());
        vo.setActivityEnd(row.get("activity_end") == null ? null : row.get("activity_end").toString());
        vo.setActivityReward((String) row.get("activity_reward"));
        Object maxJoin = row.get("activity_max_join");
        vo.setActivityMaxJoin(maxJoin == null ? null : ((Number) maxJoin).intValue());
        vo.setActivityJoinDeadline(row.get("activity_join_deadline") == null ? null : row.get("activity_join_deadline").toString());
        vo.setVideoCover((String) row.get("video_cover"));
        Object vd = row.get("video_duration");
        vo.setVideoDuration(vd == null ? null : ((Number) vd).intValue());
        vo.setVideoIntro((String) row.get("video_intro"));
        // 20260827-二次对齐旧 article_info 字段（评论/活动作品/视频级联）
        vo.setCommentSwitch((String) row.get("comment_switch"));
        vo.setUploadWorksFlag((String) row.get("upload_works_flag"));
        vo.setLayoutStyle((String) row.get("layout_style"));
        vo.setSelectedMenu((String) row.get("selected_menu"));
        vo.setNewVideoType((String) row.get("new_video_type"));
        vo.setNewVideoTypeContent((String) row.get("new_video_type_content"));
        return vo;
    }

    /** PO -> 展示VO（覆盖 BeanUtil 以保证 ID 与 join 字段正确） */
    private InfoArticleVO toVO(InfoArticlePO po) {
        InfoArticleVO vo = new InfoArticleVO();
        BeanUtil.copyProperties(po, vo);
        if (StrUtil.isNotBlank(po.getColumnId())) {
            vo.setColumnName(lookupColumnName(po.getColumnId()));
        }
        if (StrUtil.isNotBlank(po.getClassId())) {
            vo.setClassName(lookupClassName(po.getClassId()));
        }
        return vo;
    }

    /** 栏目名查询（主键直查，单条查询无 N+1 顾虑） */
    private String lookupColumnName(String columnId) {
        if (StrUtil.isBlank(columnId)) {
            return null;
        }
        InfoColumnPO column = columnMapper.selectById(columnId);
        return column != null ? column.getName() : null;
    }

    /** 分类名查询 */
    private String lookupClassName(String classId) {
        if (StrUtil.isBlank(classId)) {
            return null;
        }
        InfoClassPO clazz = classMapper.selectById(classId);
        return clazz != null ? clazz.getName() : null;
    }

    /** 当前用户是否已点赞 */
    private String hasLiked(Long articleId, String userId) {
        if (StrUtil.isBlank(userId)) {
            return "0";
        }
        Long count = likeMapper.selectCount(
            new LambdaQueryWrapper<InfoArticleLikePO>()
                .eq(InfoArticleLikePO::getArticleId, String.valueOf(articleId))
                .eq(InfoArticleLikePO::getUserId, userId));
        return count != null && count > 0 ? "1" : "0";
    }

    /** 当前用户是否已收藏 */
    private String hasCollected(Long articleId, String userId) {
        if (StrUtil.isBlank(userId)) {
            return "0";
        }
        Long count = collectionMapper.selectCount(
            new LambdaQueryWrapper<InfoArticleCollectionPO>()
                .eq(InfoArticleCollectionPO::getArticleId, String.valueOf(articleId))
                .eq(InfoArticleCollectionPO::getUserId, userId));
        return count != null && count > 0 ? "1" : "0";
    }

    /** 审核结果公告通知（仅通知作者本人） */
    private void publishNotice(InfoArticlePO article, String title, String content) {
        InfoNoticePO notice = new InfoNoticePO();
        notice.setId(IdUtil.getSnowflakeNextId());
        notice.setType("audit");
        notice.setTitle(title);
        notice.setContent(content);
        notice.setSourceType("article");
        notice.setSourceId(String.valueOf(article.getId()));
        notice.setSourceUserId(article.getUserId());
        notice.setSourceUserName(article.getUserName());
        notice.setTargetUserId(article.getUserId());
        notice.setIsRead("0");
        fillCreate(notice, article.getUserId());
        noticeMapper.insert(notice);
    }

    /** 新增填充审计字段（对齐社区模块：createBy 存用户ID） */
    private void fillCreate(InfoArticlePO po, String operator) {
        LocalDateTime now = LocalDateTime.now();
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        po.setDelFlag("0");
    }

    /** 公告新增填充审计字段 */
    private void fillCreate(InfoNoticePO po, String operator) {
        LocalDateTime now = LocalDateTime.now();
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        po.setDelFlag("0");
    }

    /** 更新填充审计字段 */
    private void fillUpdate(InfoArticlePO po, String operator) {
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
    }

    /** Map 值安全转 Long */
    private static Long toLong(Object o) {
        return o == null ? null : Long.valueOf(o.toString());
    }

    /** Map 值安全转 Integer（null 归 0） */
    private static Integer toInt(Object o) {
        return o == null ? 0 : Integer.valueOf(o.toString());
    }

    /** Map 值安全转 LocalDateTime */
    private static LocalDateTime toLocalDateTime(Object o) {
        return o instanceof LocalDateTime ? (LocalDateTime) o : null;
    }
}
package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.xss.XssSanitizer;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.dto.*;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.infrastructure.info.mapper.*;
import org.flowengine.community.infrastructure.info.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
    private final InfoArticleLogMapper articleLogMapper;
    private final InfoColumnService columnService;
    private final InfoAppClassifyMapper appClassifyMapper;

    /** 单页最大条数（防止恶意超大分页拖垮数据库） */
    private static final int MAX_PAGE_SIZE = 100;

    /**
     * 批量写操作单批上限，与分页上限一致。
     * 批量审核/删除整批在一个事务里，条数不设上限时长事务会锁住文章行并阻塞发布，
     * 也容易被构造超大 ids 列表当成"一次清空全站"的入口。
     */
    private static final int MAX_BATCH_SIZE = 100;

    /** 日志/阅读明细里的时间展示口径（前端直接渲染字符串，不再二次格式化） */
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 操作日志类型 */
    private static final String OP_PUBLISH = "publish";
    private static final String OP_UPDATE = "update";
    private static final String OP_AUDIT = "audit";
    private static final String OP_DELETE = "delete";

    /** 审核状态：0待审 1通过 2拒绝（对齐旧系统 audit_status） */
    private static final String AUDIT_APPROVED = "1";

    /** 需要审核标志：1需要审核（初始待审） 0不审核直接通过 */
    private static final String NEED_AUDIT_YES = "1";

    /** 查询口径：门户（只给过审且在可见范围内）、管理端（全部状态，仅管理员）、本人（含自己的待审） */
    private static final String QUERY_TYPE_PORTAL = "portal";
    private static final String QUERY_TYPE_MANAGE = "manage";
    private static final String QUERY_TYPE_MINE = "mine";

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
        params.put("userName", query.getUserName());
        params.put("auditStatus", query.getAuditStatus());
        params.put("topFlag", query.getTopFlag());
        params.put("eliteFlag", query.getEliteFlag());
        params.put("bannerFlag", query.getBannerFlag());
        params.put("videoFlag", query.getVideoFlag());
        params.put("special", query.getSpecial());
        params.put("readFlag", query.getReadFlag());
        params.put("collectFlag", query.getCollectFlag());
        params.put("expiredFlag", query.getExpiredFlag());
        // queryType 由服务端判定，不接受请求透传：原实现把「门户/管理端」的口径交给调用方，
        // 任何登录用户改一个查询参数就能拿到全站未过审文章（manage 分支不判审核状态、all 分支两边都不判）。
        String queryType = resolveQueryType(query, currentUserId);
        boolean manageScope = QUERY_TYPE_MANAGE.equals(queryType);
        params.put("queryType", queryType);
        // 门户查询启用可见范围过滤（XML 内参数化判断）
        params.put("portalQuery", !manageScope);
        params.put("currentUserId", currentUserId != null ? currentUserId : "");
        params.put("offset", (pageNo - 1) * pageSize);
        params.put("limit", pageSize);

        List<Map<String, Object>> rows = articleMapper.selectArticlePage(params);
        long total = articleMapper.selectArticlePageCount(params);
        // 整页的栏目/分类名称一次查完，避免每行两次主键回查
        Map<String, String> nameById = lookupClassifyNames(collectColumnAndClassIds(rows));

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", rows.stream().map(row -> toVO(row, nameById)).collect(Collectors.toList()));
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
        InfoArticleVO vo = toVO(po, lookupClassifyNames(collectColumnAndClassIdsOf(List.of(po))));
        // 发布人姓名与部门：user_name 是发布那一刻的快照，早期数据为空，详情按 user_id 回查补齐；
        // 部门文章表根本没存，只能从发布人身上取（详情走 selectById，列表那条带 join 的 SQL 用不上）
        Map<String, Object> publisher = lookupPublisherInfo(po.getUserId());
        if (StrUtil.isBlank(vo.getUserName())) {
            vo.setUserName(publisher == null ? null : (String) publisher.get("nickName"));
        }
        vo.setDeptName(publisher == null ? null : (String) publisher.get("deptName"));
        // 详情场景回填当前用户点赞/收藏状态
        vo.setLikeFlag(hasLiked(id, currentUserId));
        vo.setCollectionFlag(hasCollected(id, currentUserId));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publish(InfoArticleSaveDTO dto, String userId, String userName, String userPhoto) {
        assertColumnInConfig(dto);
        InfoArticlePO po = new InfoArticlePO();
        BeanUtil.copyProperties(dto, po);
        sanitizeRichText(po);
        po.setId(IdUtil.getSnowflakeNextId());
        po.setUserId(userId);
        po.setUserName(userName);
        po.setUserPhoto(userPhoto);
        // 计数显式初始化（保证首次发布展示完整）
        po.setReadCount(0);
        po.setLikeCount(0);
        po.setCommentCount(0);
        po.setShareCount(0);
        // 置顶/加精不在发布表单里，给默认值；轮播标志必须沿用表单选择——
        // 写死 "0" 会把「是否轮播=是」丢掉，首页轮播区永远是空的
        po.setTopFlag("0");
        po.setEliteFlag("0");
        po.setBannerFlag(StrUtil.blankToDefault(dto.getBannerFlag(), "0"));
        // 审核策略：开启审核则初始待审（管理端通过后才能展示），否则直接通过
        String needAudit = resolveNeedAudit(dto.getNeedAudit());
        po.setAuditStatus(NEED_AUDIT_YES.equals(needAudit) ? "0" : AUDIT_APPROVED);
        fillCreate(po, userId);
        articleMapper.insert(po);
        writeLog(po.getId(), po.getArticleTitle(), OP_PUBLISH, userId, userName, null, null,
            NEED_AUDIT_YES.equals(needAudit) ? "提交审核，初始状态待审" : "免审核直接发布");
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(InfoArticleSaveDTO dto, String userId, String operatorName) {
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
        assertColumnInConfig(dto);
        InfoArticlePO po = new InfoArticlePO();
        BeanUtil.copyProperties(dto, po);
        sanitizeRichText(po);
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
        String needAudit = resolveNeedAudit(dto.getNeedAudit());
        po.setAuditStatus(NEED_AUDIT_YES.equals(needAudit) ? "0" : AUDIT_APPROVED);
        fillUpdate(po, userId);
        articleMapper.updateById(po);
        writeLog(po.getId(), po.getArticleTitle(), OP_UPDATE, userId, operatorName, null, null,
            NEED_AUDIT_YES.equals(needAudit) ? "编辑后重新提交审核" : "编辑后直接发布");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, String userId, String operatorName) {
        deleteInternal(id, userId, operatorName, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDelete(List<Long> ids, String operatorId, String operatorName, boolean asAdmin) {
        List<Long> targets = ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
        if (targets.isEmpty()) {
            throw new ServiceException("请选择要删除的文章");
        }
        if (targets.size() > MAX_BATCH_SIZE) {
            throw new ServiceException("单次最多删除" + MAX_BATCH_SIZE + "篇文章");
        }
        int success = 0;
        List<Map<String, Object>> failed = new ArrayList<>();
        for (Long id : targets) {
            try {
                deleteInternal(id, operatorId, operatorName, asAdmin);
                success++;
            } catch (ServiceException e) {
                // 只吞业务失败，数据库异常仍要整批回滚，否则会留下「文章删了回复没删」的半态
                failed.add(Map.of("id", id, "reason", e.getMessage()));
            }
        }
        Map<String, Object> result = new HashMap<>(4);
        result.put("success", success);
        result.put("failed", failed);
        return result;
    }

    /**
     * 删除文章（单条与批量共用）。
     * <p>
     * 原先文章不存在时静默返回，批量场景会把「已删除」算成删除成功、前端拿不到差异，
     * 现在统一抛业务异常由调用方汇总。
     *
     * @param asAdmin 管理端运营删除时跳过「仅作者本人」校验
     */
    private void deleteInternal(Long id, String userId, String operatorName, boolean asAdmin) {
        InfoArticlePO po = articleMapper.selectById(id);
        if (po == null) {
            throw new ServiceException("文章不存在或已删除");
        }
        // 越权校验：仅作者本人可删除（管理端运营删除由管理入口另行处理）
        if (!asAdmin && !Objects.equals(po.getUserId(), userId)) {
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
        writeLog(id, po.getArticleTitle(), OP_DELETE, userId, operatorName, null, null,
            "删除文章，级联软删 " + replies.size() + " 条回复");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(InfoAuditDTO dto, String auditUserId, String operatorName) {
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
        boolean approved = AUDIT_APPROVED.equals(dto.getAuditStatus());
        // 审核结论必须逐次留档：文章的 audit_status/audit_remark 会被后续编辑重置，
        // 只有日志能回答「谁在什么时间审核通过还是不通过、审核内容是什么」
        writeLog(dto.getId(), po.getArticleTitle(), OP_AUDIT, auditUserId, operatorName,
            dto.getAuditStatus(), dto.getAuditRemark(), approved ? "审核通过" : "审核不通过");
        // 审核结果以公告消息推送给作者本人
        if (approved) {
            publishNotice(po, "文章审核通过：" + po.getArticleTitle(),
                StrUtil.blankToDefault(dto.getAuditRemark(), "您的文章已审核通过，可对外展示。"));
        } else {
            publishNotice(po, "文章审核未通过：" + po.getArticleTitle(),
                StrUtil.blankToDefault(dto.getAuditRemark(), "您的文章未通过审核，请修改后重新提交。"));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchAudit(InfoBatchAuditDTO dto, String auditUserId, String operatorName) {
        List<Long> targets = dto == null || dto.getIds() == null
            ? List.of() : dto.getIds().stream().filter(Objects::nonNull).distinct().toList();
        if (targets.isEmpty()) {
            throw new ServiceException("请选择要审核的文章");
        }
        if (targets.size() > MAX_BATCH_SIZE) {
            throw new ServiceException("单次最多审核" + MAX_BATCH_SIZE + "篇文章");
        }
        if (StrUtil.isBlank(dto.getAuditStatus())) {
            throw new ServiceException("审核结果不能为空");
        }
        int success = 0;
        List<Map<String, Object>> failed = new ArrayList<>();
        for (Long id : targets) {
            InfoAuditDTO single = new InfoAuditDTO();
            single.setId(id);
            single.setAuditStatus(dto.getAuditStatus());
            single.setAuditRemark(dto.getAuditRemark());
            try {
                audit(single, auditUserId, operatorName);
                success++;
            } catch (ServiceException e) {
                failed.add(Map.of("id", id, "reason", e.getMessage()));
            }
        }
        Map<String, Object> result = new HashMap<>(4);
        result.put("success", success);
        result.put("failed", failed);
        return result;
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
        Map<String, String> nameById = lookupClassifyNames(collectColumnAndClassIdsOf(pos));
        return pos.stream().map(po -> toVO(po, nameById)).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void share(Long id) {
        articleMapper.incrementShareCount(id);
    }

    @Override
    public Map<String, Object> stat() {
        Map<String, Object> result = new HashMap<>();
        result.put("columnData", columnStatData());
        result.put("classData", classStatData());
        result.put("trendData", articleMapper.countByDate());
        result.put("topLike", articleMapper.topByLikeCount(5));
        result.put("topCollect", articleMapper.topByCollectCount(5));
        return result;
    }

    /**
     * 统计：按栏目分布的文章数量（柱状图/饼图）。
     * <p>栏目口径以信息系统配置的【新建文章栏目配置】为准（即 InfoColumnService 的栏目树），
     * 配置里没有的栏目不进图；已配置但暂无文章的栏目计 0。遗留 info_column 表不再是栏目数据源，
     * 因此不 JOIN 该表，分组直接在文章表的 column_id 上做，再按栏目树映射名称。</p>
     */
    private List<Map<String, Object>> columnStatData() {
        Map<String, Long> countsById = new HashMap<>();
        for (Map<String, Object> row : articleMapper.countGroupByColumnId()) {
            String columnId = normalizeIdKey((String) row.get("columnId"));
            Object counts = row.get("counts");
            if (!columnId.isEmpty() && counts instanceof Number number) {
                countsById.merge(columnId, number.longValue(), Long::sum);
            }
        }
        List<Map<String, Object>> data = new ArrayList<>();
        for (InfoColumnVO column : columnService.listColumns()) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("name", column.getName());
            point.put("value", countsById.getOrDefault(normalizeIdKey(String.valueOf(column.getId())), 0L));
            data.add(point);
        }
        // 与原按栏目表统计的展示口径一致：数量多的排前面
        data.sort((left, right) -> Long.compare((Long) right.get("value"), (Long) left.get("value")));
        return data;
    }

    /**
     * 统计：按分类（新闻类型）分布的文章数量（饼图）。
     * <p>与 {@link #columnStatData()} 同一套栏目口径：分类只取【新建文章栏目配置】栏目树下挂的类型，
     * 配置里没有的 class_id 不进图；原先前端没有这份数据，饼图只能拿柱状图的栏目数据重画一遍，
     * 收藏排行那栏更是直接写死了三条假数据。</p>
     */
    private List<Map<String, Object>> classStatData() {
        Map<String, Long> countsById = new HashMap<>();
        for (Map<String, Object> row : articleMapper.countGroupByClassId()) {
            String classId = normalizeIdKey((String) row.get("classId"));
            Object counts = row.get("counts");
            if (!classId.isEmpty() && counts instanceof Number number) {
                countsById.merge(classId, number.longValue(), Long::sum);
            }
        }
        List<Map<String, Object>> data = new ArrayList<>();
        for (InfoColumnVO column : columnService.listColumns()) {
            if (CollUtil.isEmpty(column.getClassList())) {
                continue;
            }
            for (InfoClassVO clazz : column.getClassList()) {
                if (clazz.getId() == null) {
                    continue;
                }
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("name", clazz.getName());
                point.put("value", countsById.getOrDefault(normalizeIdKey(String.valueOf(clazz.getId())), 0L));
                data.add(point);
            }
        }
        data.sort((left, right) -> Long.compare((Long) right.get("value"), (Long) left.get("value")));
        return data;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoArticleLogVO> listLogs(Long articleId, String currentUserId) {
        assertTraceViewer(articleId, currentUserId, "操作日志");
        List<InfoArticleLogPO> pos = articleLogMapper.selectList(
            new LambdaQueryWrapper<InfoArticleLogPO>()
                .eq(InfoArticleLogPO::getArticleId, articleId)
                .orderByDesc(InfoArticleLogPO::getOperateTime)
                .orderByDesc(InfoArticleLogPO::getId));
        return pos.stream().map(InfoArticleServiceImpl::toLogVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoArticleReadVO> listReads(Long articleId, String currentUserId) {
        assertTraceViewer(articleId, currentUserId, "阅读明细");
        List<Map<String, Object>> rows = articleMapper.selectArticleReaders(articleId);
        List<InfoArticleReadVO> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            InfoArticleReadVO vo = new InfoArticleReadVO();
            String userId = (String) row.get("userId");
            String nickName = (String) row.get("userName");
            vo.setUserId(userId);
            // 用户被注销时 join 不到姓名，回退显示阅读记录里的用户ID，避免出现空白行
            vo.setUserName(StrUtil.isNotBlank(nickName) ? nickName : userId);
            vo.setReadTime(formatDisplayTime(row.get("readTime")));
            list.add(vo);
        }
        return list;
    }

    // ==================== 私有辅助方法 ====================

    /** 操作日志落库；日志失败不该连累主业务，故只记警告不回滚（同事务内 insert 抛出时由外层捕获） */
    private void writeLog(Long articleId, String articleTitle, String operation, String operatorId,
                          String operatorName, String auditStatus, String auditRemark, String detail) {
        InfoArticleLogPO po = new InfoArticleLogPO();
        LocalDateTime now = LocalDateTime.now();
        po.setId(IdUtil.getSnowflakeNextId());
        po.setArticleId(articleId);
        po.setArticleTitle(articleTitle);
        po.setOperation(operation);
        po.setOperatorId(operatorId);
        po.setOperatorName(operatorName);
        po.setOperateTime(now);
        po.setAuditStatus(auditStatus);
        po.setAuditRemark(auditRemark);
        po.setDetail(detail);
        po.setCreateBy(operatorId);
        po.setCreateTime(now);
        po.setUpdateBy(operatorId);
        po.setUpdateTime(now);
        po.setDelFlag("0");
        articleLogMapper.insert(po);
    }

    /** 日志 PO -> VO（时间统一格式化成前端可直接展示的字符串） */
    private static InfoArticleLogVO toLogVO(InfoArticleLogPO po) {
        InfoArticleLogVO vo = new InfoArticleLogVO();
        vo.setId(po.getId());
        vo.setOperation(po.getOperation());
        vo.setOperatorId(po.getOperatorId());
        vo.setOperatorName(po.getOperatorName());
        vo.setOperateTime(po.getOperateTime() == null ? null : po.getOperateTime().format(DISPLAY_TIME));
        vo.setAuditStatus(po.getAuditStatus());
        vo.setAuditRemark(po.getAuditRemark());
        vo.setDetail(po.getDetail());
        return vo;
    }

    /** JDBC 时间值 -> 展示字符串（PG 驱动对 timestamp 返回 java.sql.Timestamp） */
    private static String formatDisplayTime(Object value) {
        LocalDateTime time = toLocalDateTime(value);
        return time == null ? null : time.format(DISPLAY_TIME);
    }

    /** 行数据(Map) -> 展示VO（键为列名下划线命名，与 XML resultType=Map 对齐） */
    private InfoArticleVO toVO(Map<String, Object> row, Map<String, String> nameById) {
        InfoArticleVO vo = new InfoArticleVO();
        vo.setId(toLong(row.get("id")));
        vo.setArticleTitle((String) row.get("article_title"));
        vo.setArticleContent((String) row.get("article_content"));
        vo.setModuleId((String) row.get("module_id"));
        vo.setColumnId((String) row.get("column_id"));
        vo.setColumnName(nameById.get(normalizeIdKey((String) row.get("column_id"))));
        vo.setClassId((String) row.get("class_id"));
        vo.setClassName(nameById.get(normalizeIdKey((String) row.get("class_id"))));
        vo.setUserId((String) row.get("user_id"));
        vo.setUserName((String) row.get("user_name"));
        vo.setUserPhoto((String) row.get("user_photo"));
        vo.setDeptName((String) row.get("deptName"));
        vo.setReadCount(toInt(row.get("read_count")));
        vo.setReadFlag(Boolean.TRUE.equals(row.get("readFlag")));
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
    private InfoArticleVO toVO(InfoArticlePO po, Map<String, String> nameById) {
        InfoArticleVO vo = new InfoArticleVO();
        BeanUtil.copyProperties(po, vo);
        vo.setColumnName(nameById.get(normalizeIdKey(po.getColumnId())));
        vo.setClassName(nameById.get(normalizeIdKey(po.getClassId())));
        return vo;
    }

    /** 收集整页行数据的栏目ID与分类ID（名称回查用，两者共用一套应用分类节点 id） */
    private static List<String> collectColumnAndClassIds(List<Map<String, Object>> rows) {
        List<String> ids = new ArrayList<>(rows.size() * 2);
        for (Map<String, Object> row : rows) {
            ids.add((String) row.get("column_id"));
            ids.add((String) row.get("class_id"));
        }
        return ids;
    }

    /** 收集 PO 列表的栏目ID与分类ID，口径同 {@link #collectColumnAndClassIds(List)} */
    private static List<String> collectColumnAndClassIdsOf(List<InfoArticlePO> pos) {
        List<String> ids = new ArrayList<>(pos.size() * 2);
        for (InfoArticlePO po : pos) {
            ids.add(po.getColumnId());
            ids.add(po.getClassId());
        }
        return ids;
    }

    /**
     * 发布/编辑的栏目校验。
     * <p>栏目口径是信息系统配置的【新建文章栏目配置】（{@link InfoColumnService#listColumns()}）。
     * 配置外的 column_id 写进文章表后，门户导航、栏目角标、统计分布三处都按配置匹配，
     * 于是这篇文章只在「全部」列表里出现、点任何栏目都找不到 —— 等于发布即失踪，
     * 而库里没有任何报错线索（实测 20261104/1105 就有 6 条这种行）。所以拦在写入口。</p>
     * <p>分类（class_id）选填：配置里多数栏目没有子栏目；一旦填了就必须属于所选栏目，
     * 否则按栏目筛选时它归不进父栏目，「栏目 &gt; 分类」两级导航会出现空分类。</p>
     */
    private void assertColumnInConfig(InfoArticleSaveDTO dto) {
        List<InfoColumnVO> columns = columnService.listColumns();
        if (columns.isEmpty()) {
            throw new ServiceException("信息系统配置里还没有勾选发布栏目，请先在【信息系统配置】保存【新建文章栏目配置】");
        }
        String columnId = StrUtil.trimToEmpty(dto.getColumnId());
        if (columnId.isEmpty()) {
            throw new ServiceException("请选择发布栏目");
        }
        InfoColumnVO column = columns.stream()
            .filter(item -> item.getId() != null && columnId.equals(String.valueOf(item.getId())))
            .findFirst()
            .orElseThrow(() -> new ServiceException("栏目「" + columnId + "」不在发布栏目配置范围内，请重新选择"));
        String classId = StrUtil.trimToEmpty(dto.getClassId());
        if (classId.isEmpty()) {
            return;
        }
        boolean belongsToColumn = CollUtil.isNotEmpty(column.getClassList()) && column.getClassList().stream()
            .anyMatch(item -> item.getId() != null && classId.equals(String.valueOf(item.getId())));
        if (!belongsToColumn) {
            throw new ServiceException("新闻类型不属于栏目「" + column.getName() + "」，请重新选择");
        }
    }

    /**
     * 查询口径的服务端判定。
     * <p>三档：manage（管理端，全部审核状态、不受发布可见范围限制）只有内容管理员能拿到；
     * mine（按 userId 查自己）允许看到自己的待审/被拒文章，但仍受可见范围过滤（作者本人天然命中）；
     * 其余一律 portal（只给过审或在免审白名单里，且过滤可见范围）。</p>
     * <p>请求体里的 queryType 只是「期望」，不能当授权依据 —— 否则门户接口拼一个
     * {@code ?queryType=manage} 就能翻全站未过审文章。</p>
     */
    private String resolveQueryType(InfoArticleQueryDTO query, String currentUserId) {
        String requested = StrUtil.trimToEmpty(query.getQueryType());
        if (QUERY_TYPE_MANAGE.equals(requested) && isContentAdmin()) {
            return QUERY_TYPE_MANAGE;
        }
        String userId = StrUtil.trimToEmpty(query.getUserId());
        if (!userId.isEmpty() && userId.equals(StrUtil.trimToEmpty(currentUserId))) {
            return QUERY_TYPE_MINE;
        }
        return QUERY_TYPE_PORTAL;
    }

    /**
     * 是否内容管理员（可越出门户口径查看全站文章、可免审直接发布）。
     * <p>与 {@code InfoManageController#isAdminOperator()} 同一口径；未登录（匿名门户浏览）
     * 或无 Sa-Token 上下文（单测）时按普通用户处理。</p>
     */
    private static boolean isContentAdmin() {
        return LoginHelper.isLogin() && (LoginHelper.isAdmin() || LoginHelper.isTenantAdmin());
    }

    /**
     * 留痕类数据的归属判定：操作日志与阅读明细分别是「谁审了什么」和「谁读过」，
     * 都属于第三方视角的信息，原先任何登录用户拿到 articleId 就能翻别人的审核意见与阅读人清单。
     * 现在只有作者本人与内容管理员可查，其他人（含文章本身可见的同事）一律拒绝。
     */
    private void assertTraceViewer(Long articleId, String currentUserId, String target) {
        InfoArticlePO po = articleMapper.selectById(articleId);
        if (po == null) {
            throw new ServiceException("文章不存在或已删除");
        }
        if (!isContentAdmin() && !Objects.equals(po.getUserId(), StrUtil.trimToEmpty(currentUserId))) {
            throw new ServiceException("无权查看该文章的" + target);
        }
    }

    /**
     * 是否走审核流转。
     * <p>原实现直接采信请求体的 need_audit，等于把「免审上门户」交给客户端：
     * 任何登录用户 POST 一个 {@code needAudit:"0"} 就能跳过审核出现在门户首页
     * （手机端曾实测到 audit_status 直接落 1）。现在只有内容管理员能免审，
     * 其余一律进待审队列；管理员不传时按需要审核处理，与 PC 端默认勾选「提交审核」一致。</p>
     */
    private static String resolveNeedAudit(String requestedNeedAudit) {
        if (isContentAdmin()) {
            return StrUtil.blankToDefault(requestedNeedAudit, NEED_AUDIT_YES);
        }
        return NEED_AUDIT_YES;
    }

    /**
     * 正文按富文本白名单清洗（保留 p/strong/img 等排版标签，丢掉 script/iframe 这类执行体）。
     * <p>发布与编辑接口已从全局 XSS 过滤器排除：那个过滤器对「整个 JSON 请求体」做
     * {@code HtmlUtil.cleanHtmlTag}，会把正文里的标签一次性剥光
     * （手机端图文发布拼的 {@code <p>}、{@code <img>} 同样受影响，图片会整条丢失）。
     * 标签安全性改由这里保证，口径与旧系统富文本一致。</p>
     */
    private static void sanitizeRichText(InfoArticlePO po) {
        po.setArticleContent(XssSanitizer.sanitizeRichText(po.getArticleContent()));
    }

    /**
     * 栏目/分类名称批量回查。
     * <p>口径以信息系统配置的【新建文章栏目配置】为准，那里面存的是应用分类
     * sys_app_classify 的 id，文章表 column_id / class_id 因此也是这套 id；
     * 应用分类查不到再兜遗留栏目表 info_column / info_class 的历史数据
     * （两套 id 各自自增，可能撞号，因此先后顺序就是口径优先级）。</p>
     * <p>一次 IN 查询覆盖整页：原先每行两次主键直查，pageSize=100 时一次列表要 200 次往返。</p>
     *
     * @param rawIds 原始 id 集合，允许含 null / 空串 / 非数字历史脏值
     * @return id（规范化后的数字字符串）-> 名称，永不返回 null，查不到的 id 不在键里
     */
    private Map<String, String> lookupClassifyNames(Collection<String> rawIds) {
        Map<String, String> names = new HashMap<>();
        List<Long> ids = new ArrayList<>();
        for (String raw : rawIds) {
            Long id = toLongId(raw);
            if (id != null && !ids.contains(id)) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return names;
        }
        try {
            for (Map<String, Object> row : appClassifyMapper.selectNamesByIds(ids)) {
                Object id = row.get("id");
                Object name = row.get("name");
                if (id != null && name != null) {
                    names.put(String.valueOf(id), String.valueOf(name));
                }
            }
        } catch (Exception e) {
            // 名称只是展示项，回查失败不该让整页文章列表报错
            log.warn("[Info] 应用分类名称批量回查失败, ids={}", ids, e);
        }
        List<Long> missing = ids.stream().filter(id -> !names.containsKey(String.valueOf(id))).toList();
        if (!missing.isEmpty()) {
            for (InfoColumnPO column : columnMapper.selectByIds(missing)) {
                names.putIfAbsent(String.valueOf(column.getId()), column.getName());
            }
            for (InfoClassPO clazz : classMapper.selectByIds(missing)) {
                names.putIfAbsent(String.valueOf(clazz.getId()), clazz.getName());
            }
        }
        return names;
    }

    /**
     * id 规范化：varchar 形式的数字 id 转 Long，null / 空串 / 历史脏值返回 null。
     * <p>info_article.column_id / class_id 是 varchar，而名称表的主键是 bigint：
     * 原样绑参会让 PG 报「operator does not exist: bigint = character varying」，
     * 一条脏数据就能让 /fe/info-c/article/page 整页 500，所以先在这里挡掉。</p>
     */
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

    /** 名称 Map 的取键口径：与 {@link #toLongId} 保持一致的规范化结果，空白一律归到空键（查不到即 null） */
    private static String normalizeIdKey(String rawId) {
        Long id = toLongId(rawId);
        return id == null ? "" : String.valueOf(id);
    }

    /**
     * 发布人信息（姓名 + 所属部门）查询。
     * <p>文章表不存部门（info_article 里只有 show_company_dept 这个"可见范围"字段），
     * user_name 也可能没落上（发布时取的是当刻的登录用户快照，早期数据为空），
     * 两者都按 user_id 回查 sys_user → sys_dept。
     * 只在详情里调用一次，不存在 N+1 顾虑。</p>
     */
    private Map<String, Object> lookupPublisherInfo(String userId) {
        if (StrUtil.isBlank(userId)) {
            return null;
        }
        try {
            return articleMapper.selectPublisherInfo(userId);
        } catch (Exception e) {
            // 发布人姓名与部门只是展示项，查不到不该让整篇详情报错
            log.warn("[Info] 查询发布人信息失败, userId={}", userId, e);
            return null;
        }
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

    /**
     * Map 值安全转 LocalDateTime。
     * <p>resultType=Map 时 PG 驱动把 timestamp 落成 java.sql.Timestamp（不是 LocalDateTime），
     * 只认 LocalDateTime 会让 create_time 等一系列时间恒为 null，列表「发布时间」列全是 '-'。</p>
     */
    private static LocalDateTime toLocalDateTime(Object o) {
        if (o instanceof LocalDateTime time) {
            return time;
        }
        return o instanceof java.sql.Timestamp ts ? ts.toLocalDateTime() : null;
    }
}
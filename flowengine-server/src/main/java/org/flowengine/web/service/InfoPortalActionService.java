package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 信息门户 Action 的领域服务统一入口（20261226-chenweihua）：
 * 全部委派 InfoArticleService（真实表 info_article），修正旧 info.article.* 指向 article_info 的口径错位；
 * 不直写表、不复制可见范围/审核规则。
 */
@Service
@RequiredArgsConstructor
public class InfoPortalActionService implements InfoPortalActionPort {

    private static final String PERM_READ = "community:group:query";
    private static final String PERM_PUBLISH = "community:group:add";
    private static final String ACTION_PUBLISH = "infoportal.article.publish";
    private static final String ACTION_UPDATE = "infoportal.article.update";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final InfoArticleService articleService;
    private final D2ActionSupport support;

    @Override
    public Map<String, Object> listArticles(String keyword, String columnId, String classId,
                                            String readFlag, String collectFlag, String expiredFlag,
                                            Integer pageNo, Integer pageSize) {
        support.requirePermission(PERM_READ);
        int num = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int size = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        InfoArticleQueryDTO query = new InfoArticleQueryDTO();
        query.setKeyword(blankToNull(keyword));
        query.setColumnId(blankToNull(columnId));
        query.setClassId(blankToNull(classId));
        query.setReadFlag(blankToNull(readFlag));
        query.setCollectFlag(blankToNull(collectFlag));
        query.setExpiredFlag(blankToNull(expiredFlag));
        query.setQueryType("portal");
        query.setPageNo(num);
        query.setPageSize(size);
        Map<String, Object> page = articleService.page(query, String.valueOf(support.actorId()));
        List<?> rows = page != null && page.get("list") instanceof List<?> list ? list : List.of();
        Object total = page == null ? null : page.get("total");
        long count = total instanceof Number n ? n.longValue() : rows.size();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows);
        out.put("count", count);
        out.put("pageNum", num);
        out.put("pageSize", size);
        return out;
    }

    @Override
    public Map<String, Object> getArticleDetail(Long id) {
        support.requirePermission(PERM_READ);
        if (id == null) {
            throw new ServiceException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", articleService.detail(id, String.valueOf(support.actorId())));
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishArticle(String articleTitle, String articleContent,
                                              String columnId, String classId, String description,
                                              String image, String keywords, String special,
                                              String bannerFlag, String needAudit, String requestKey) {
        String tenantId = support.requirePermission(PERM_PUBLISH);
        if (articleTitle == null || articleTitle.isBlank()) {
            throw new ServiceException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: articleTitle");
        }
        if (articleContent == null || articleContent.isBlank()) {
            throw new ServiceException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: articleContent");
        }
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("articleTitle", articleTitle);
        args.put("articleContent", articleContent);
        args.put("columnId", columnId);
        args.put("classId", classId);
        args.put("description", description);
        String key = resolveKey(ACTION_PUBLISH, requestKey, args);
        SysD2AiProjection replay = support.findReplay(tenantId, key);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setArticleTitle(articleTitle.trim());
        dto.setArticleContent(articleContent);
        dto.setColumnId(blankToNull(columnId));
        dto.setClassId(blankToNull(classId));
        dto.setDescription(blankToNull(description));
        dto.setImage(blankToNull(image));
        dto.setKeywords(blankToNull(keywords));
        dto.setSpecial(blankToNull(special));
        dto.setBannerFlag(blankToNull(bannerFlag));
        if (needAudit != null && !needAudit.isBlank()) {
            dto.setNeedAudit(needAudit.trim());
        }
        Long id = articleService.publish(dto, String.valueOf(support.actorId()), safeNickName(), null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("articleTitle", dto.getArticleTitle());
        result.put("needAudit", dto.getNeedAudit());
        // Outbox 事件 InfoPortalArticlePublished 由 Action Gateway 按 Manifest events 统一发布，
        // 这里不再 appendEvent，避免同一请求写入两条 Outbox（20261227-chenweihua）
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_PUBLISH, String.valueOf(id),
                support.writeJson(result), key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateArticle(Long id, String articleTitle, String articleContent,
                                             String columnId, String classId, String description,
                                             String image, String keywords, String special,
                                             String bannerFlag, String needAudit, String requestKey) {
        String tenantId = support.requirePermission(PERM_PUBLISH);
        if (id == null) {
            throw new ServiceException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        if (articleTitle == null || articleTitle.isBlank()) {
            throw new ServiceException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: articleTitle");
        }
        if (articleContent == null || articleContent.isBlank()) {
            throw new ServiceException("[INFOPORTAL_PARAM_REQUIRED] 缺少必填参数: articleContent");
        }
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("id", String.valueOf(id));
        args.put("articleTitle", articleTitle);
        args.put("articleContent", articleContent);
        args.put("columnId", columnId);
        args.put("classId", classId);
        args.put("description", description);
        String key = resolveKey(ACTION_UPDATE, requestKey, args);
        SysD2AiProjection replay = support.findReplay(tenantId, key);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setId(id);
        dto.setArticleTitle(articleTitle.trim());
        dto.setArticleContent(articleContent);
        dto.setColumnId(blankToNull(columnId));
        dto.setClassId(blankToNull(classId));
        dto.setDescription(blankToNull(description));
        dto.setImage(blankToNull(image));
        dto.setKeywords(blankToNull(keywords));
        dto.setSpecial(blankToNull(special));
        dto.setBannerFlag(blankToNull(bannerFlag));
        if (needAudit != null && !needAudit.isBlank()) {
            dto.setNeedAudit(needAudit.trim());
        }
        // 仅作者本人可编辑、编辑后重新进入审核 —— 规则在领域服务，这里不复制
        articleService.update(dto, String.valueOf(support.actorId()), safeNickName());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(id));
        result.put("articleTitle", dto.getArticleTitle());
        result.put("updated", true);
        // Outbox 事件 InfoPortalArticleUpdated 由 Action Gateway 按 Manifest events 统一发布
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_UPDATE, String.valueOf(id),
                support.writeJson(result), key);
        return support.result(result, row, false);
    }

    // ==================== 内部工具 ====================

    private static String safeNickName() {
        try {
            return LoginHelper.getNickName();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String resolveKey(String action, String explicit, Map<String, Object> args) {
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(args).getBytes(StandardCharsets.UTF_8));
            return "ai:" + action + ":" + HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception e) {
            throw new ServiceException("[INFOPORTAL_KEY_DERIVE_FAILED] 幂等键派生失败");
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

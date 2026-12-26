package org.flowengine.studio.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioRelease;
import org.flowengine.studio.domain.repository.StudioReleaseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio 发布/导出治理应用服务。
 * <p>
 * 发布与导出只把项目页面快照固化到 {@code studio_release}，不修改页面内容；
 * 回退以发布快照为权威，先为每个受影响的页面创建版本快照，再以显式申请人身份
 * 经 {@link StudioPageApplicationService#updateOwned} 写回页面，并追加一条回退审计记录。
 */
@Service
@RequiredArgsConstructor
public class StudioReleaseApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_LABEL_LENGTH = 255;
    private static final int MAX_LIST_LIMIT = 50;
    private static final int MAX_SNAPSHOT_CHARS = 8_000_000;

    private final StudioReleaseRepository studioReleaseRepository;
    private final StudioPageApplicationService studioPageApplicationService;
    private final StudioVersionApplicationService studioVersionApplicationService;
    private final StudioAccessGuard studioAccessGuard;

    /** 查询项目的发布/导出审计列表（不含快照大字段）。 */
    public List<StudioRelease> listOwned(String tenantId, Long userId, boolean admin,
                                         Long projectId, String kind, int limit) {
        requireIdentityAndAccess(tenantId, userId, admin, projectId);
        String normalizedKind = normalizeKind(kind, true);
        int safeLimit = Math.max(1, Math.min(limit, MAX_LIST_LIMIT));
        return studioReleaseRepository.selectListByProject(projectId, normalizedKind, safeLimit);
    }

    /** 查看某条发布/导出记录详情（含快照 JSON）。 */
    public StudioRelease getOwned(String tenantId, Long userId, boolean admin, Long releaseId) {
        requireIdentity(tenantId, userId);
        if (releaseId == null) {
            throw new ServiceException("发布记录ID不能为空");
        }
        StudioRelease release = studioReleaseRepository.selectById(releaseId);
        if (release == null) {
            throw new ServiceException("发布/导出记录不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(release.getProjectId(), userId, admin);
        return release;
    }

    /** 创建发布或导出记录：固化项目页面快照与内容摘要，不修改页面。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOwned(String tenantId, Long userId, boolean admin, Long projectId,
                                          String kind, String releaseLabel, Long pageId) {
        requireIdentityAndAccess(tenantId, userId, admin, projectId);
        String normalizedKind = normalizeKind(kind, false);
        String label = normalizeLabel(releaseLabel, normalizedKind.equals("PUBLISH") ? "发布" : "导出");
        List<StudioPage> pages = loadPages(tenantId, userId, admin, projectId, pageId);
        if (pages.isEmpty()) {
            throw new ServiceException("项目没有可发布/导出的页面");
        }
        ArrayNode pageArray = MAPPER.createArrayNode();
        for (StudioPage page : pages) {
            ObjectNode item = MAPPER.createObjectNode();
            item.put("id", page.getId());
            item.put("pageName", page.getPageName() == null ? "" : page.getPageName());
            item.put("sortOrder", page.getSortOrder() == null ? 0 : page.getSortOrder());
            item.put("width", page.getWidth() == null ? 1440 : page.getWidth());
            item.put("height", page.getHeight() == null ? 900 : page.getHeight());
            if (page.getBackground() == null) {
                item.putNull("background");
            } else {
                item.put("background", page.getBackground());
            }
            item.put("content", page.getContent() == null ? "{}" : page.getContent());
            item.put("revision", page.getRevision() == null ? 0 : page.getRevision());
            pageArray.add(item);
        }
        String snapshot = pageArray.toString();
        if (snapshot.length() > MAX_SNAPSHOT_CHARS) {
            throw new ServiceException("项目页面内容总量过大，无法生成发布/导出快照");
        }
        if ("PUBLISH".equals(normalizedKind)) {
            studioReleaseRepository.supersedeActive(projectId, "PUBLISH");
        }
        LocalDateTime now = LocalDateTime.now();
        StudioRelease release = new StudioRelease()
                .setProjectId(projectId)
                .setKind(normalizedKind)
                .setReleaseLabel(label)
                .setSnapshotJson(snapshot)
                .setPageCount(pages.size())
                .setStatus("PUBLISH".equals(normalizedKind) ? "ACTIVE" : "EXPORTED")
                .setContentDigest(digest(snapshot))
                .setVersion(1)
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now);
        studioReleaseRepository.insert(release);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("releaseId", String.valueOf(release.getId()));
        out.put("projectId", String.valueOf(projectId));
        out.put("kind", normalizedKind);
        out.put("releaseLabel", label);
        out.put("pageCount", release.getPageCount());
        out.put("contentDigest", release.getContentDigest());
        out.put("status", release.getStatus());
        out.put("createTime", release.getCreateTime());
        return out;
    }

    /**
     * 回退到指定发布快照：先为每个目标页面创建版本快照，再以显式申请人身份写回页面；
     * 旧 ACTIVE 发布记录置 SUPERSEDED，并追加一条回退审计发布记录。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollbackOwned(String tenantId, Long userId, boolean admin, Long releaseId) {
        requireIdentity(tenantId, userId);
        if (releaseId == null) {
            throw new ServiceException("发布记录ID不能为空");
        }
        StudioRelease target = studioReleaseRepository.selectById(releaseId);
        if (target == null) {
            throw new ServiceException("发布记录不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(target.getProjectId(), userId, admin);
        if (!"PUBLISH".equals(target.getKind())) {
            throw new ServiceException("只有发布记录支持回退");
        }
        ArrayNode pages = parseSnapshotPages(target.getSnapshotJson());
        if (pages.isEmpty()) {
            throw new ServiceException("发布快照为空，无法回退");
        }
        int restored = 0;
        for (JsonNode item : pages) {
            Long pageId = item.path("id").asLong();
            if (pageId <= 0) {
                throw new ServiceException("发布快照包含非法页面ID");
            }
            StudioPage current = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
            if (!target.getProjectId().equals(current.getProjectId())) {
                throw new ServiceException("发布快照页面与项目归属不一致");
            }
            studioVersionApplicationService.createSnapshotOwned(tenantId, userId, admin,
                    target.getProjectId(), pageId, "回滚前快照 · " + clipLabel(target.getReleaseLabel()));
            String content = item.hasNonNull("content") ? item.get("content").asText() : "{}";
            studioPageApplicationService.updateOwned(tenantId, userId, admin, pageId, current.getRevision(),
                    null, null, null, null, content);
            restored++;
        }
        studioReleaseRepository.supersedeActive(target.getProjectId(), "PUBLISH");
        LocalDateTime now = LocalDateTime.now();
        String rollbackLabel = normalizeLabel("回滚至：" + target.getReleaseLabel(), "回滚");
        StudioRelease audit = new StudioRelease()
                .setProjectId(target.getProjectId())
                .setKind("PUBLISH")
                .setReleaseLabel(rollbackLabel)
                .setSnapshotJson(target.getSnapshotJson())
                .setPageCount(pages.size())
                .setStatus("ACTIVE")
                .setContentDigest(target.getContentDigest())
                .setVersion(1)
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now);
        studioReleaseRepository.insert(audit);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("releaseId", String.valueOf(audit.getId()));
        out.put("sourceReleaseId", String.valueOf(target.getId()));
        out.put("projectId", String.valueOf(target.getProjectId()));
        out.put("restoredPages", restored);
        out.put("status", "ACTIVE");
        out.put("contentDigest", audit.getContentDigest());
        return out;
    }

    private List<StudioPage> loadPages(String tenantId, Long userId, boolean admin, Long projectId, Long pageId) {
        if (pageId != null) {
            StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
            if (!projectId.equals(page.getProjectId())) {
                throw new ServiceException("页面不属于指定项目");
            }
            return List.of(page);
        }
        return studioPageApplicationService.selectListWithContentByProject(projectId);
    }

    private ArrayNode parseSnapshotPages(String snapshotJson) {
        try {
            JsonNode root = MAPPER.readTree(snapshotJson == null || snapshotJson.isBlank() ? "[]" : snapshotJson);
            if (!root.isArray()) {
                throw new ServiceException("发布快照格式损坏");
            }
            return (ArrayNode) root;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("发布快照格式损坏");
        }
    }

    private static String normalizeKind(String kind, boolean allowBlank) {
        if (StringUtils.isBlank(kind)) {
            if (allowBlank) {
                return null;
            }
            throw new ServiceException("发布类型不能为空");
        }
        String upper = kind.trim().toUpperCase(java.util.Locale.ROOT);
        if (!"PUBLISH".equals(upper) && !"EXPORT".equals(upper)) {
            throw new ServiceException("发布类型仅支持 PUBLISH / EXPORT");
        }
        return upper;
    }

    private static String normalizeLabel(String label, String fallback) {
        String value = StringUtils.isBlank(label) ? fallback : label.trim();
        if (value.length() > MAX_LABEL_LENGTH) {
            throw new ServiceException("发布标签不能超过 " + MAX_LABEL_LENGTH + " 个字符");
        }
        return value;
    }

    private static String clipLabel(String label) {
        if (label == null) {
            return "";
        }
        return label.length() <= 200 ? label : label.substring(0, 200);
    }

    private static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                hex.append(String.format("%02x", bytes[i]));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new ServiceException("发布内容摘要计算失败");
        }
    }

    private void requireIdentity(String tenantId, Long userId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioReleaseApplicationService");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private void requireIdentityAndAccess(String tenantId, Long userId, boolean admin, Long projectId) {
        requireIdentity(tenantId, userId);
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
    }
}
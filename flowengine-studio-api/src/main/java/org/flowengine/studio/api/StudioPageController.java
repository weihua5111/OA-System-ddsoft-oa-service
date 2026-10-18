package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Studio 页面 REST 接口
 * <p>
 * 编辑器的主要读写入口：页面列表、页面内容加载与保存、页面排序。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/page")
public class StudioPageController {

    private final StudioPageApplicationService studioPageService;

    /** 查询某项目的页面列表（不含 content 大字段） */
    @GetMapping("/list/{projectId}")
    public R<List<StudioPage>> list(@PathVariable String projectId) {
        Long longId = parseIdSafely(projectId);
        if (longId == null) {
            log.warn("[StudioPage] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioPageService.selectListByProject(longId));
    }

    /** 查询页面详情（含 content 快照） */
    @GetMapping("/{id}")
    public R<StudioPage> getInfo(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[StudioPage] 无效的页面ID格式: {}", id);
            return R.fail("页面ID格式错误");
        }
        return R.ok(studioPageService.selectById(longId));
    }

    /** 新建页面（返回字符串 ID）
     * 20261008-chenweihua：新增页面改变项目结构，失效 preview-bundle 缓存。
     */
    @PostMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<String> add(@RequestBody StudioPage entity) {
        Long id = studioPageService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /**
     * 保存页面内容（含乐观锁与大小校验，编辑器调用最频繁的接口）
     * <p>
     * 20260916-chenweihua: 返回保存后的新 revision 而不是空响应。
     * 乐观锁每成功一次就把 revision 加 1，前端必须拿到新值才能继续下一次保存，
     * 否则第二次保存会带着已过期的版本号，直接报「已被其他会话修改」。
     * 20261008-chenweihua：保存后主动失效 preview-bundle 缓存，保证预览即时刷新。
     * 前端保存 body 不含 projectId，故用 allEntries 全清（见 StudioCanvasController 说明）。
     */
    @PutMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Integer> edit(@RequestBody StudioPage entity) {
        // 20261007-chenweihua：保存入口只写结构化 debug 日志，避免标准输出脱离统一采集。
        log.debug("[StudioPage] PUT /studio/page 到达: pageId={}, revision={}",
                entity.getId(), entity.getRevision());
        try {
            int newRevision = studioPageService.update(entity);
            return R.ok(newRevision);
        } catch (Exception e) {
            log.error("[StudioPage] 保存失败: pageId={}, revision={}, error={}",
                    entity.getId(), entity.getRevision(), e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 页面按 id 差分保存（方案 (b)）。
     * <p>
     * 请求体形如：{"id":"1859...","revision":12,"upserts":[{节点对象}...],"deletes":["rc_x"...],"view":{"x":0,"y":0,"zoom":1}}
     * view 可选：视口有变时随补丁携带，不传则顶层 view 原样保留。20261006-chenweihua
     * 只传新增/变更的完整节点与被删节点 id，服务端按 id 合入已有 content，走与整页 PUT 相同的乐观锁。
     * 20261006-chenweihua
     * 20261008-chenweihua：差分保存同样改变页面内容，保存后必须失效 preview-bundle 缓存。
     *
     * 20261009-chenweihua：这里把请求体里的 JsonNode（Jackson 3）转成 JSON 字符串再交给应用层。
     * 起因是跨 Jackson 大版本：请求体由 Spring 消息转换器（Boot 4 = tools.jackson）反序列化，
     * 而应用层/领域层的合并逻辑是 Jackson 2（com.fasterxml）。让两家的节点对象直接相交会抛
     * ClassCastException，所以在 HTTP 边界这里统一转成字符串——领域层从此只认字符串，
     * 与「用哪个 Jackson 反序列化请求体」彻底解耦。
     */
    @PutMapping("/patch")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Integer> patch(@RequestBody StudioPagePatchRequest body) {
        Long id = body.getId() == null ? null : parseIdSafely(body.getId());
        log.debug("[StudioPage] PUT /studio/page/patch 到达: pageId={}, revision={}",
                body.getId(), body.getRevision());
        try {
            int newRevision = studioPageService.updateByPatch(
                    id, body.getRevision(), toJsonStrings(body.getUpserts()),
                    body.getDeletes() == null ? null : new java.util.HashSet<>(body.getDeletes()),
                    toJsonString(body.getView()));
            return R.ok(newRevision);
        } catch (Exception e) {
            log.error("[StudioPage] 保存补丁失败: pageId={}, revision={}, error={}",
                    body.getId(), body.getRevision(), e.getMessage(), e);
            throw e;
        }
    }

    /** Jackson 3 节点 → JSON 字符串；null 元素/空列表原样交给应用层按「缺省即空」处理 */
    private static List<String> toJsonStrings(List<JsonNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(nodes.size());
        for (JsonNode node : nodes) {
            out.add(node == null || node.isNull() ? null : node.toString());
        }
        return out;
    }

    /** 单个 Jackson 3 节点 → JSON 字符串；null / JSON null 都归一成 null（= 本次不带view） */
    private static String toJsonString(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }

        return node.toString();
    }

    /**
     * 批量更新页面排序
     *
     * 请求体形如：[{"id":"1859...","sortOrder":1},{"id":"1859...","sortOrder":2}]
     * ID 用字符串传入，服务端内部转 Long，避免前端精度丢失。
     * 20261008-chenweihua：排序变化影响预览顺序，失效 preview-bundle 缓存。
     */
    @PutMapping("/order")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> updateOrder(@RequestBody List<Map<String, Object>> orders) {
        studioPageService.updateSortOrders(orders);
        return R.ok();
    }

    /**
     * 批量软删进回收站
     * <p>
     * 20261008-chenweihua：删除页面改变项目结构，失效 preview-bundle 缓存。
     */
    @DeleteMapping("/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioPage] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的页面");
        }
        studioPageService.softDeleteByIds(idList);
        return R.ok();
    }

    /** 回收站列表。20260922-chenweihua */
    @GetMapping("/trash/{projectId}")
    public R<List<StudioPage>> trash(@PathVariable String projectId) {
        Long longId = parseIdSafely(projectId);
        if (longId == null) {
            log.warn("[StudioPage] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioPageService.selectTrashByProject(longId));
    }

    /**
     * 从回收站恢复。20260922-chenweihua
     * 20261008-chenweihua：恢复页面改变项目结构，失效 preview-bundle 缓存。
     */
    @PutMapping("/restore/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> restore(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要恢复的页面");
        }
        studioPageService.restoreByIds(idList);
        return R.ok();
    }

    /**
     * 回收站彻底删除。20260922-chenweihua
     * 20261008-chenweihua：彻底删除页面改变项目结构，失效 preview-bundle 缓存。
     */
    @DeleteMapping("/purge/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> purge(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要彻底删除的页面");
        }
        studioPageService.purgeByIds(idList);
        return R.ok();
    }

    // ===================== 私有工具方法 =====================

    /** 安全解析单个 String ID 为 Long；为空、非正数（0/负）或格式异常返回 null */
    private Long parseIdSafely(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            long value = Long.valueOf(id.trim());
            // N2-10：与 StudioIds.parse 对齐，雪花 ID 恒为正数，拒绝 0/负数
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 安全解析逗号分隔的 ID 列表，跳过空项、非正数（0/负）与非法项 */
    private List<Long> parseIdListSafely(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        long value = Long.valueOf(s);
                        // N2-10：与 StudioIds.parseList 对齐，拒绝 0/负数
                        return value > 0 ? value : null;
                    } catch (NumberFormatException e) {
                        log.warn("[StudioPage] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }
}

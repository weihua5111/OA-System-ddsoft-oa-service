package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 页面 REST 接口
 * <p>
 * 编辑器的主要读写入口：页面列表、页面内容加载与保存、页面排序。
 * <p>
 * <b>20261214 缓存失效口径（清单 P0-5）</b>：本类的写接口原先都挂
 * {@code @CacheEvict(allEntries = true)}，保存一次就把<b>所有项目</b>的预览包缓存清空。
 * 现在改为在应用层按「本次真正动过的 projectId」精准失效（页面写路径本来就已经把项目 ID
 * 读出来了），Controller 不再承担缓存职责。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/page")
@SaCheckLogin
public class StudioPageController {

    private final StudioPageApplicationService studioPageService;
    private final StudioWriteActionPort studioWriteActionPort;

    /**
     * 查询某项目的页面列表（默认不含 content 大字段）
     *
     * @param withFirstContent 可选。true = 给 sort_order 升序的第一页附带 content，
     *                         让编辑器首屏「列表 + 首页内容」一次拿齐，省掉一次
     *                         {@code GET /studio/page/{id}} 往返（清单 A1）。
     *                         不传 / false 时行为与改造前完全一致。
     */
    @GetMapping("/list/{projectId}")
    public R<List<StudioPage>> list(@PathVariable String projectId,
                                    @RequestParam(required = false, defaultValue = "false")
                                    boolean withFirstContent) {
        Long longId = parseIdSafely(projectId);
        if (longId == null) {
            log.warn("[StudioPage] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioPageService.selectListByProject(longId, withFirstContent));
    }

    /**
     * 查询页面详情（含 content 快照）
     * <p>
     * 支持弱 ETag 协商（清单 D5）：客户端带 {@code If-None-Match} 且与当前版本一致时返回 304 无 body，
     * 避免同一页每次打开都整页重传。
     * <p>
     * 用弱 ETag（{@code W/"..."}）：响应体是 JSON，理论上存在「语义等价但字节不同」的序列化，
     * 强 ETag 会把这种等价误判成变更。响应同时下发 {@code Cache-Control: no-cache}
     * （可缓存但每次必须回源校验），页面保存后 revision 必变，协商立刻失效。
     * <p>
     * <b>20261214 修正</b>：ETag 原先只由「页 ID + revision」构成，漏了协作压实这条写路径 ——
     * {@code StudioCollabApplicationService#writePageContents} 直接写 {@code studio_page.content}
     * 并刷新 {@code update_time}，但<b>不递增 revision</b>（递增会让正在协作的客户端下一次保存撞 409）。
     * 于是压实后 ETag 不变，浏览器回源拿到 304，读端继续用旧内容 —— 实测「节点已移动并落库，
     * 同一浏览器里再读仍是旧坐标」。因此 ETag 加上 {@code update_time}：它是压实与 HTTP 保存
     * 两条写路径都会刷新的字段，revision 不变而内容变了也能被识别。
     */
    @GetMapping("/{id}")
    public ResponseEntity<R<StudioPage>> getInfo(
            @PathVariable String id,
            @RequestHeader(value = "If-None-Match", required = false) String ifNoneMatch) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[StudioPage] 无效的页面ID格式: {}", id);
            return ResponseEntity.ok(R.fail("页面ID格式错误"));
        }
        StudioPage page = studioPageService.selectById(longId);
        String etag = weakEtag(longId, page == null ? null : page.getRevision(),
                page == null ? null : page.getUpdateTime());
        if (matchesEtag(ifNoneMatch, etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .cacheControl(CacheControl.noCache())
                    .eTag(etag)
                    .build();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .eTag(etag)
                .body(R.ok(page));
    }

    /** 新建页面（返回字符串 ID）
     * 新增页面改变项目结构，失效 preview-bundle 缓存。
     */
    @PostMapping
    public R<String> add(@RequestBody StudioPage entity) {
        // 20261227-chenweihua：新建页面统一委派 Action Gateway（studio.page.create），
        // 补齐 legacy 读取的 canvasId/sortOrder/content/background；返回字符串 ID 保持既有形状。
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("projectId", StudioRestActionSupport.text(entity.getProjectId()));
        args.put("pageName", entity.getPageName());
        StudioRestActionSupport.putIfNotNull(args, "width", entity.getWidth());
        StudioRestActionSupport.putIfNotNull(args, "height", entity.getHeight());
        StudioRestActionSupport.putIfNotNull(args, "canvasId", StudioRestActionSupport.text(entity.getCanvasId()));
        StudioRestActionSupport.putIfNotNull(args, "sortOrder", entity.getSortOrder());
        StudioRestActionSupport.putIfNotNull(args, "content", entity.getContent());
        StudioRestActionSupport.putIfNotNull(args, "background", entity.getBackground());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.page.create", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        String id = StudioRestActionSupport.text(StudioRestActionSupport.result(outcome), "pageId");
        // 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", id);
    }

    /**
     * 保存页面内容（含乐观锁与大小校验，编辑器调用最频繁的接口）
     * <p>
     * 返回保存后的新 revision 而不是空响应。
     * 乐观锁每成功一次就把 revision 加 1，前端必须拿到新值才能继续下一次保存，
     * 否则第二次保存会带着已过期的版本号，直接报「已被其他会话修改」。
     * 保存后主动失效 preview-bundle 缓存，保证预览即时刷新。
     * 20261214 起由应用层按该项目 projectId 精准失效（原先 allEntries 全清所有项目）。
     */
    @PutMapping
    public R<Integer> edit(@RequestBody StudioPage entity) {
        // 保存入口只写结构化 debug 日志，避免标准输出脱离统一采集。
        log.debug("[StudioPage] PUT /studio/page 到达: pageId={}, revision={}",
                entity.getId(), entity.getRevision());
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "pageId", StudioRestActionSupport.text(entity.getId()));
        StudioRestActionSupport.putIfNotNull(args, "revision", entity.getRevision());
        StudioRestActionSupport.putIfNotNull(args, "pageName", entity.getPageName());
        StudioRestActionSupport.putIfNotNull(args, "width", entity.getWidth());
        StudioRestActionSupport.putIfNotNull(args, "height", entity.getHeight());
        StudioRestActionSupport.putIfNotNull(args, "background", entity.getBackground());
        StudioRestActionSupport.putIfNotNull(args, "content", entity.getContent());
        // 20261227-chenweihua：REST 兼容入口统一委派 Action Gateway（studio.page.update），
        // 与 AI 原生 /action/invoke 共用同一 Policy / 幂等 / HITL / Outbox / 审计链。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.page.update", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.integerValue(StudioRestActionSupport.result(outcome).get("revision")));
    }

    /**
     * 页面按 id 差分保存（方案 (b)）。
     * <p>
     * 请求体形如：{"id":"1859...","revision":12,"upserts":[{节点对象}...],"deletes":["rc_x"...],"view":{"x":0,"y":0,"zoom":1}}
     * view 可选：视口有变时随补丁携带，不传则顶层 view 原样保留。
     * 只传新增/变更的完整节点与被删节点 id，服务端按 id 合入已有 content，走与整页 PUT 相同的乐观锁。
     * 差分保存同样改变页面内容，保存后按 projectId 精准失效 preview-bundle 缓存（应用层执行）。
     *
     * 这里把请求体里的 JsonNode（Jackson 3）转成 JSON 字符串再交给应用层。
     * 起因是跨 Jackson 大版本：请求体由 Spring 消息转换器（Boot 4 = tools.jackson）反序列化，
     * 而应用层/领域层的合并逻辑是 Jackson 2（com.fasterxml）。让两家的节点对象直接相交会抛
     * ClassCastException，所以在 HTTP 边界这里统一转成字符串——领域层从此只认字符串，
     * 与「用哪个 Jackson 反序列化请求体」彻底解耦。
     */
    @PutMapping("/patch")
    public R<Integer> patch(@RequestBody StudioPagePatchRequest body) {
        Long id = body.getId() == null ? null : parseIdSafely(body.getId());
        log.debug("[StudioPage] PUT /studio/page/patch 到达: pageId={}, revision={}",
                body.getId(), body.getRevision());
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "pageId", StudioRestActionSupport.text(id));
        StudioRestActionSupport.putIfNotNull(args, "revision", body.getRevision());
        if (body.getUpserts() != null) {
            args.put("upserts", toUpsertMaps(body.getUpserts()));
        }
        if (body.getDeletes() != null) {
            args.put("deletes", new ArrayList<>(body.getDeletes()));
        }
        Map<String, Object> view = toViewMap(body.getView());
        if (view != null) {
            args.put("view", view);
        }
        // 20261227-chenweihua：差分保存统一委派 Action Gateway（studio.page.patch），
        // 请求体里的 Jackson 3 节点在此边界转成通用 Map 交给网关，业务合并规则仍在领域服务。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.page.patch", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.integerValue(StudioRestActionSupport.result(outcome).get("revision")));
    }

    /** 页面补丁节点解析器（Jackson 2，与应用层 NodePatchApplier 同源，避免跨 Jackson 大版本） */
    private static final com.fasterxml.jackson.databind.ObjectMapper PATCH_JSON =
            new com.fasterxml.jackson.databind.ObjectMapper();

    /** Jackson 3 节点 → 通用 Map（Action 契约 upserts 为 array&lt;object&gt;；JSON null 节点跳过） */
    private static List<Map<String, Object>> toUpsertMaps(List<JsonNode> nodes) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (nodes == null) {
            return out;
        }
        for (JsonNode node : nodes) {
            if (node == null || node.isNull()) {
                continue;
            }
            try {
                out.add(PATCH_JSON.readValue(node.toString(),
                        new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
                        }));
            } catch (Exception e) {
                throw new IllegalArgumentException("节点补丁解析失败: " + e.getMessage(), e);
            }
        }
        return out;
    }

    /** 视口节点 → 通用 Map；null / JSON null 都归一成 null（= 本次不带 view） */
    private static Map<String, Object> toViewMap(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        try {
            return PATCH_JSON.readValue(node.toString(),
                    new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
                    });
        } catch (Exception e) {
            throw new IllegalArgumentException("视口参数解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 批量更新页面排序
     *
     * 请求体形如：[{"id":"1859...","sortOrder":1},{"id":"1859...","sortOrder":2}]
     * ID 用字符串传入，服务端内部转 Long，避免前端精度丢失。
     * 排序变化影响预览顺序，失效 preview-bundle 缓存。
     * 失效由应用层按去重后的 projectId 精准执行（清单 D3 顺带把事务内逐条查库改成批量）。
     */
    @PutMapping("/order")
    public R<Void> updateOrder(@RequestBody List<Map<String, Object>> orders) {
        studioPageService.updateSortOrders(orders);
        return R.ok();
    }

    /**
     * 批量软删进回收站
     * <p>
     * 删除页面改变项目结构，失效 preview-bundle 缓存。
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioPage] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的页面");
        }
        studioPageService.softDeleteByIds(idList);
        return R.ok();
    }

    /** 回收站列表。 */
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
     * 从回收站恢复。
     * 恢复页面改变项目结构，失效 preview-bundle 缓存。
     */
    @PutMapping("/restore/{ids}")
    public R<Void> restore(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要恢复的页面");
        }
        studioPageService.restoreByIds(idList);
        return R.ok();
    }

    /**
     * 回收站彻底删除。
     * 彻底删除页面改变项目结构，失效 preview-bundle 缓存。
     */
    @DeleteMapping("/purge/{ids}")
    public R<Void> purge(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要彻底删除的页面");
        }
        studioPageService.purgeByIds(idList);
        return R.ok();
    }

    // ===================== 私有工具方法 =====================

    /**
     * 构造页面的弱 ETag：{@code W/"page-<id>-<rev>-<updateTime>"}。
     * <p>
     * revision 是页面内容与元数据的唯一乐观锁计数，HTTP 保存成功必 +1；
     * update_time 覆盖「协作压实直接写 content、不递增 revision」这条路径（见 getInfo 注释）。
     * 两者任一变化 ETag 就变，带 id 避免不同页取值相同导致误命中。
     * revision / updateTime 为 null 时按 0 / 空串处理（历史数据）。
     */
    private static String weakEtag(Long pageId, Integer revision, java.time.LocalDateTime updateTime) {
        return "W/\"page-" + pageId + "-" + (revision == null ? 0 : revision)
                + "-" + (updateTime == null ? "" : updateTime) + "\"";
    }

    /**
     * 判断请求头 {@code If-None-Match} 是否命中当前 ETag。
     * <p>
     * 按 RFC 9110 允许客户端一次带多个候选（逗号分隔），并支持 {@code *}；
     * 弱比较：两侧都去掉 {@code W/} 前缀后比较，因为服务端只下发弱 ETag。
     */
    private static boolean matchesEtag(String ifNoneMatch, String etag) {
        if (ifNoneMatch == null || ifNoneMatch.isBlank() || etag == null) {
            return false;
        }
        String target = stripWeak(etag);
        for (String candidate : ifNoneMatch.split(",")) {
            String trimmed = candidate.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if ("*".equals(trimmed)) {
                return true;
            }
            if (target.equals(stripWeak(trimmed))) {
                return true;
            }
        }
        return false;
    }

    /** 去掉弱校验前缀 {@code W/}，用于弱比较。 */
    private static String stripWeak(String value) {
        String trimmed = value.trim();
        return trimmed.startsWith("W/") ? trimmed.substring(2) : trimmed;
    }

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

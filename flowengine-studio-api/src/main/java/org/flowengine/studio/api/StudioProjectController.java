package org.flowengine.studio.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.flowengine.studio.application.dto.StudioPreviewFingerprint;
import org.flowengine.studio.application.support.StudioPreviewBundleCache;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioProject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Studio 项目 REST 接口
 *
 * 20260916-chenweihua: 所有路径参数统一用 String 接收再转 Long。
 * 原因是 19 位雪花 ID 经 JavaScript Number 必然丢精度（最大安全整数 2^53-1 仅 16 位），
 * 前端只能把它当字符串传；若后端用 Long 接参，格式异常时会直接返回 400，
 * 而用 String 接收可以给出可读的错误提示，也便于日志排查。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/project")
public class StudioProjectController {

    private final StudioProjectApplicationService studioProjectService;
    /** 20261009-chenweihua：预览包缓存下沉到独立 Bean，避免 Controller 自调用绕过 AOP 缓存切面 */
    private final StudioPreviewBundleCache studioPreviewBundleCache;

    /**
     * 分页查询项目列表
     *
     * @param pageNum     当前页码（默认 1）
     * @param pageSize    每页条数（默认 12，与列表页三列布局对齐）
     * @param projectName 项目名称（模糊查询）
     * @param projectType 项目类型（融合口径下前端不再传，留作兼容）
     * @param starred     是否收藏
     */
    @GetMapping("/list")
    public R<TableDataInfo<StudioProject>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "12") Integer pageSize,
            @RequestParam(required = false) String projectName,
            @RequestParam(required = false) String projectType,
            @RequestParam(required = false) String starred) {
        IPage<StudioProject> page = studioProjectService.selectPage(pageNum, pageSize, projectName, projectType, starred);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 分页查询项目列表（兼容 POST /page 习惯用法）
     * <p>
     * 20260917-chenweihua：正式前端走 GET /list；部分工具/旧习惯会 POST /studio/project/page。
     * 若不单独声明，路径会命中 GET /{id}（id=page）从而报「不支持 POST」。
     * 查询参数与 GET /list 相同，body 可选覆盖同名字段。
     */
    @PostMapping("/page")
    public R<TableDataInfo<StudioProject>> page(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "12") Integer pageSize,
            @RequestParam(required = false) String projectName,
            @RequestParam(required = false) String projectType,
            @RequestParam(required = false) String starred,
            @RequestBody(required = false) Map<String, Object> body) {
        if (body != null) {
            pageNum = intOrDefault(body.get("pageNum"), pageNum);
            pageSize = intOrDefault(body.get("pageSize"), pageSize);
            projectName = strOrDefault(body.get("projectName"), projectName);
            projectType = strOrDefault(body.get("projectType"), projectType);
            starred = strOrDefault(body.get("starred"), starred);
        }
        IPage<StudioProject> page = studioProjectService.selectPage(pageNum, pageSize, projectName, projectType, starred);
        return R.ok(TableDataInfo.build(page));
    }

    /** 查询项目详情 */
    @GetMapping("/{id}")
    public R<StudioProject> getInfo(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[StudioProject] 无效的项目ID格式: {}", id);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioProjectService.selectById(longId));
    }

    /** 查询项目下的页面数量 */
    @GetMapping("/{id}/pageCount")
    public R<Long> pageCount(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioProjectService.countPages(longId));
    }

    /**
     * 预览冷路径一次拉齐包（含全页 content）。
     * 20261008-chenweihua：由浏览器 ETag/304 协商缓存改为后端缓存（studioPreviewBundle），
     * 保存接口主动 @CacheEvict 失效，前端不再依赖 If-None-Match，始终从后台读取最新数据。
     * 此前 ETag 逻辑：项目/页面/画布 revision 变化后 304 失效，但缓存仍在前端浏览器侧，
     * 改画布尺寸/背景后前端可能继续复用旧缓存；改由后端统一缓存后，保存即失效、预览即时生效。
     *
     * 20261009-chenweihua：修复 Redis 缓存反序列化失败
     * （SerializationException: Could not read JSON:Cannot construct instance of ResponseEntity）。
     * 根因：本方法原返回 ResponseEntity 并直接 @Cacheable，而 ResponseEntity 是 Spring 的
     * HTTP 包装类，无无参构造器且不可 Jackson 反序列化—— Caffeine 内存缓存不做序列化所以
     * 一直没暴露，20261009 缓存介质换成 Redis（StudioCacheConfig）后必然触发。
     * 修法：缓存下沉到 {@link StudioPreviewBundleCache}（独立 Bean，跨 Bean 调用以保证
     * AOP 缓存切面生效），此处只做 HTTP 包装与 R 响应契约。
     */
    @GetMapping("/{id}/preview-bundle")
    public ResponseEntity<R<StudioPreviewBundle>> previewBundle(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            // 参数非法不进缓存：否则 badRequest 结果会被写入缓存并留存至 TTL 结束（5 分钟）
            log.warn("[StudioProject] preview-bundle 无效项目ID: {}", id);
            return ResponseEntity.badRequest().body(R.fail("项目ID格式错误"));
        }
        return ResponseEntity.ok(R.ok(studioPreviewBundleCache.loadPreviewBundle(longId)));
    }

    /**
     * 预览保鲜指纹（20261028-chenweihua）。
     * <p>
     * 用途：预览页把 preview-bundle 缓存在浏览器 IndexedDB，每次进入先打这个
     * 几百字节的接口比对指纹——一致直接渲染本地缓存，不一致（编辑器保存过）
     * 才重拉完整 bundle。指纹实时聚合、服务端不缓存（口径见应用服务注释）。
     * <p>
     * 响应必须 no-store：指纹若被浏览器缓存，「保鲜检查」就退化成
     * 「和缓存比缓存」，编辑后的变化永远探测不到。
     */
    @GetMapping("/{id}/preview-fingerprint")
    public ResponseEntity<R<StudioPreviewFingerprint>> previewFingerprint(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[StudioProject] preview-fingerprint 无效项目ID: {}", id);
            return ResponseEntity.badRequest()
                    .cacheControl(CacheControl.noStore())
                    .body(R.fail("项目ID格式错误"));
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(R.ok(studioProjectService.selectPreviewFingerprint(longId)));
    }

    /** 新建项目（返回字符串 ID，避免前端 JSON Number 精度丢失）
     * 20261008-chenweihua：新增项目改变项目结构，失效 preview-bundle 缓存。
     */
    @PostMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<String> add(@RequestBody StudioProject entity) {
        Long id = studioProjectService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /**
     * 修改项目（含乐观锁校验）
     * <p>
     * 20260916-chenweihua: 返回更新后的新 revision，前端需用它覆盖本地值，
     * 否则连续两次保存会带过期版本号，第二次必然报冲突。
     * 20261008-chenweihua：保存后主动失效 preview-bundle 缓存，保证预览即时刷新。
     * 与画布/页面保存统一用 allEntries 全清，避免 Long/String key 形式差异导致失效不命中。
     */
    @PutMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Integer> edit(@RequestBody StudioProject entity) {
        // 20261007-chenweihua：保存入口只写结构化 debug 日志，避免大字段调试进入标准输出。
        log.debug("[StudioSave] PUT /studio/project 到达: projectId={}, revision={}, libraryJsonLength={}",
                entity.getId(), entity.getRevision(),
                entity.getLibraryJson() == null ? null : entity.getLibraryJson().length());
        return R.ok(studioProjectService.update(entity));
    }

    /**
     * 切换收藏状态
     *
     * 20260916-chenweihua: 单独开一个接口而不是复用 PUT /studio/project。
     * 收藏是列表页的高频轻操作，走主更新接口会要求前端先取到 revision，
     * 多一次请求且容易与编辑器的保存互相打断。
     */
    @PutMapping("/star/{id}")
    public R<Void> star(@PathVariable String id, @RequestParam String starred) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            return R.fail("项目ID格式错误");
        }
        studioProjectService.toggleStarred(longId, starred);
        // 20261009-chenweihua：starred 是 StudioPreviewBundle.project 的字段之一，
        // 收藏后必须失效该项目缓存，否则预览里仍显示收藏前的旧值。
        // 用精确失效而非 allEntries —— 收藏是列表页高频轻操作，
        // allEntries 会连带清空所有项目的预览包，代价与收益不成比例。
        studioPreviewBundleCache.evictProject(longId);
        return R.ok();
    }

    /** 批量删除项目（逗号分隔的 ID 字符串）
     * 20261008-chenweihua：删除项目后失效其 preview-bundle 缓存。
     */
    @DeleteMapping("/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioProject] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的项目");
        }
        studioProjectService.deleteByIds(idList);
        return R.ok();
    }

    // ===================== 私有工具方法 =====================

    /**
     * 安全解析单个 String ID 为 Long
     *
     * @param id 字符串形式的 ID
     * @return 解析成功且为正数返回 Long；为空、非正数（0/负）或格式异常返回 null（调用方需判空）
     */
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

    /** body 字段转 int，解析失败则用默认值 */
    private static Integer intOrDefault(Object value, Integer defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** body 字段转 String，空则用默认值 */
    private static String strOrDefault(Object value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? defaultValue : s;
    }

    /**
     * 安全解析逗号分隔的 ID 列表
     * <p>
     * 跳过空项与格式错误项，保证返回的列表中每个元素都是有效 Long。
     *
     * @param ids 逗号分隔的 ID 字符串，如 "123,456"
     * @return 有效 ID 列表（可能为空，但不会为 null）
     */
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
                        log.warn("[StudioProject] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }
}

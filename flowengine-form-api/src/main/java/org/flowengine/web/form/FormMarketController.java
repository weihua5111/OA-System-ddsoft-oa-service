package org.flowengine.web.form;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.application.formmarket.dto.FormCategoryVO;
import org.flowengine.form.application.formmarket.dto.FormMarketPublishDTO;
import org.flowengine.form.domain.model.aggregate.FormMarketCategoryCount;
import org.flowengine.form.application.formmarket.dto.FormMarketQueryDTO;
import org.flowengine.form.application.formmarket.dto.FormMarketVO;
import org.flowengine.form.application.formmarket.service.IFormMarketAppService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 20260730-陈伟华-表单市场 Controller（完整版）
 * <p>
 * 暴露前端 /formMarket/* 接口，对接 IFormMarketAppService。
 * <p>
 * 数据源：{@code fe_form_market} 表。
 * 写入时机：
 *   1) 用户在 /formdesign "新建表单" 时勾选【上架市场】，由
 *      FormDesignApplicationService 在保存后调用
 *      IFormMarketAppService.syncFromFormDesign() 同步写入；
 *   2) 用户也可直接调用 /formMarket/publish 手动上架。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/formMarket")
@Tag(name = "表单市场", description = "表单市场对外 API")
public class FormMarketController {

    private final IFormMarketAppService formMarketService;

    // ============================================================
    // 列表 / 搜索
    // ============================================================

    @GetMapping("/list")
    @Operation(summary = "获取表单市场分页列表")
    public R<Page<FormMarketVO>> list(FormMarketQueryDTO query) {
        try {
            return R.ok(formMarketService.getMarketPage(query));
        } catch (Exception e) {
            log.error("获取表单市场列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    @PostMapping("/list")
    @Operation(summary = "获取表单市场分页列表（POST）")
    public R<Page<FormMarketVO>> listPost(@RequestBody FormMarketQueryDTO query) {
        try {
            return R.ok(formMarketService.getMarketPage(query));
        } catch (Exception e) {
            log.error("获取表单市场列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    @GetMapping("/search")
    @Operation(summary = "搜索表单市场")
    public R<Page<FormMarketVO>> search(FormMarketQueryDTO query) {
        try {
            return R.ok(formMarketService.searchForms(query));
        } catch (Exception e) {
            log.error("搜索表单市场失败", e);
            return R.fail("搜索失败：" + e.getMessage());
        }
    }

    @PostMapping("/search")
    @Operation(summary = "搜索表单市场（POST）")
    public R<Page<FormMarketVO>> searchPost(@RequestBody FormMarketQueryDTO query) {
        try {
            return R.ok(formMarketService.searchForms(query));
        } catch (Exception e) {
            log.error("搜索表单市场失败", e);
            return R.fail("搜索失败：" + e.getMessage());
        }
    }

    // ============================================================
    // 详情
    // ============================================================

    @GetMapping("/{id}")
    @Operation(summary = "获取表单市场详情")
    public R<FormMarketVO> detail(@PathVariable Long id) {
        try {
            return R.ok(formMarketService.getMarketDetail(id));
        } catch (Exception e) {
            log.error("获取表单市场详情失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    // ============================================================
    // 发布 / 下架
    // ============================================================

    @PostMapping("/publish")
    @Operation(summary = "发布表单到市场")
    public R<Long> publish(@RequestBody FormMarketPublishDTO dto) {
        try {
            // R2-F-04：创建人以登录态为准，不信任前端传入 createBy；源表单归属由服务层校验（FX-1 批次）
            dto.setCreateBy(LoginHelper.getUserIdStr());
            return R.ok(formMarketService.publishForm(dto));
        } catch (Exception e) {
            log.error("发布表单到市场失败", e);
            return R.fail("发布失败：" + e.getMessage());
        }
    }

    /**
     * 20260730-新增：表单设计器保存时的同步钩子
     */
    @PostMapping("/sync")
    @Operation(summary = "同步表单到市场（表单设计器保存时调用）")
    public R<Long> sync(@RequestBody FormMarketPublishDTO dto) {
        try {
            // R2-F-04：创建人以登录态为准，不信任前端传入 createBy
            dto.setCreateBy(LoginHelper.getUserIdStr());
            return R.ok(formMarketService.syncFromFormDesign(dto));
        } catch (Exception e) {
            log.error("同步表单到市场失败", e);
            return R.fail("同步失败：" + e.getMessage());
        }
    }

    @PostMapping("/unpublish")
    @Operation(summary = "下架表单")
    public R<Void> unpublish(@RequestParam Long id) {
        try {
            // R2-F-04：仅市场记录创建人或管理员可下架他人表单
            FormMarketVO detail = formMarketService.getMarketDetail(id);
            if (detail == null) {
                return R.fail("市场记录不存在");
            }
            String currentUser = LoginHelper.getUserIdStr();
            if (!LoginHelper.isAdmin() && !currentUser.equals(detail.getCreateBy())) {
                return R.fail("无权下架他人发布的表单");
            }
            formMarketService.unpublishForm(id);
            return R.ok();
        } catch (Exception e) {
            log.error("下架表单失败", e);
            return R.fail("下架失败：" + e.getMessage());
        }
    }

    // ============================================================
    // 收藏
    // ============================================================

    @PostMapping("/favorite")
    @Operation(summary = "收藏表单")
    public R<Void> favorite(@RequestParam Long marketId) {
        try {
            formMarketService.favoriteForm(marketId);
            return R.ok();
        } catch (Exception e) {
            log.error("收藏表单失败", e);
            return R.fail("收藏失败：" + e.getMessage());
        }
    }

    @PostMapping("/unfavorite")
    @Operation(summary = "取消收藏表单")
    public R<Void> unfavorite(@RequestParam Long marketId) {
        try {
            formMarketService.unfavoriteForm(marketId);
            return R.ok();
        } catch (Exception e) {
            log.error("取消收藏失败", e);
            return R.fail("取消收藏失败：" + e.getMessage());
        }
    }

    @GetMapping("/favorites")
    @Operation(summary = "获取收藏列表")
    public R<List<FormMarketVO>> favorites() {
        try {
            return R.ok(formMarketService.getFavoriteList());
        } catch (Exception e) {
            log.error("获取收藏列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    @GetMapping("/isFavorited")
    @Operation(summary = "检查是否已收藏")
    public R<Boolean> isFavorited(@RequestParam Long marketId) {
        try {
            return R.ok(formMarketService.getMarketDetail(marketId).getIsFavorited());
        } catch (Exception e) {
            log.warn("检查收藏状态失败: {}", e.getMessage());
            return R.ok(false);
        }
    }

    // ============================================================
    // 使用（克隆为模板）
    // ============================================================

    @PostMapping("/use")
    @Operation(summary = "使用表单（创建副本）")
    public R<String> use(@RequestParam Long marketId) {
        try {
            return R.ok(formMarketService.useForm(marketId));
        } catch (Exception e) {
            log.error("使用表单失败", e);
            return R.fail("使用失败：" + e.getMessage());
        }
    }

    // ============================================================
    // 分类（来自 /sys/appClassify 的 businessType='form' 一级分类）
    // ============================================================

    @Autowired(required = false)
    private org.springframework.web.client.RestClient.Builder restClientBuilder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @GetMapping("/categories")
    @Operation(summary = "获取表单分类列表（来自 app-classify 业务类型）")
    public R<List<FormCategoryVO>> categories(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        try {
            return R.ok(loadFormMarketCategories(authorization));
        } catch (Exception e) {
            log.error("获取表单分类失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260825-获取各市场属性分类下的表单数量统计。
     * 用于前端在 /form-market/form-market?_full=1 页面的分类按钮上显示角标，如"精品表单(4)"。
     * 统计范围：仅已发布(market_status='published')且已审核(review_status='approved')的表单。
     * 各属性字段(recommend/boutique/selected/useMost/justIn)为 '1' 的独立计数。
     */
    @GetMapping("/categoryCounts")
    @Operation(summary = "获取各市场属性分类下的表单数量统计")
    public R<List<FormMarketCategoryCount>> categoryCounts() {
        try {
            return R.ok(formMarketService.getCategoryCounts());
        } catch (Exception e) {
            log.error("获取市场属性分类统计失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260730-陈伟华-调 /sys/appClassify/list，过滤业务类型=form 的一级分类
     * <p>
     * 调用方：表单市场前端 /form-market 页面的"分类"按钮组
     * 数据源：分类管理（/app-classify）维护的 sys_app_classify 表
     */
    @SuppressWarnings("unchecked")
    private List<FormCategoryVO> loadFormMarketCategories(String authorization) {
        if (restClientBuilder == null) {
            log.warn("[formMarket/categories] RestClient.Builder 未注入，回退到空列表");
            return Collections.emptyList();
        }
        String token = authorization == null ? "" : authorization;
        try {
            String body = restClientBuilder.baseUrl("http://localhost:8083").build().get()
                    .uri("/sys/appClassify/list")
                    .header(HttpHeaders.AUTHORIZATION, token)
                    .retrieve()
                    .body(String.class);
            if (body == null || body.isBlank()) {
                return Collections.emptyList();
            }
            Map<String, Object> resp = objectMapper.readValue(body, new TypeReference<Map<String, Object>>() {});
            if (!Integer.valueOf(200).equals(resp.get("code"))) {
                log.warn("[formMarket/categories] 上游返回非 200: {}", body);
                return Collections.emptyList();
            }
            List<Map<String, Object>> raw = (List<Map<String, Object>>) resp.get("data");
            if (raw == null) return Collections.emptyList();

            List<FormCategoryVO> result = new ArrayList<>(raw.size());
            for (Map<String, Object> item : raw) {
                String businessType = Objects.toString(item.get("businessType"), "");
                Integer level = toInt(item.get("level"));
                Integer status = toInt(item.get("status"));
                // 只取表单业务类型的一级启用分类
                if (!"form".equalsIgnoreCase(businessType)) continue;
                if (level == null || level != 1) continue;
                if (status == null || status != 1) continue;

                FormCategoryVO vo = new FormCategoryVO();
                Object idObj = item.get("id");
                vo.setId(idObj == null ? null : toLong(idObj));
                vo.setName(Objects.toString(item.get("name"), ""));
                vo.setCode(Objects.toString(item.get("code"), ""));
                vo.setSort(toInt(item.get("sort")));
                vo.setIcon(Objects.toString(item.get("icon"), ""));
                vo.setDescription(Objects.toString(item.get("remark"), ""));
                vo.setFormCount(toInt(item.get("appCount")));
                result.add(vo);
            }
            // 按 sort 升序
            result.sort((a, b) -> {
                Integer sa = a.getSort() == null ? 0 : a.getSort();
                Integer sb = b.getSort() == null ? 0 : b.getSort();
                return sa.compareTo(sb);
            });
            return result;
        } catch (Exception e) {
            log.warn("[formMarket/categories] 调用 /sys/appClassify/list 失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private static Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(o.toString().trim()); }
        catch (NumberFormatException e) { return null; }
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try { return Long.parseLong(o.toString().trim()); }
        catch (NumberFormatException e) { return null; }
    }

    // ============================================================
    // 推荐 / 热门
    // ============================================================

    @GetMapping("/recommend")
    @Operation(summary = "推荐表单")
    public R<List<FormMarketVO>> recommend(@RequestParam(defaultValue = "10") Integer limit) {
        try {
            return R.ok(formMarketService.getRecommendForms(limit));
        } catch (Exception e) {
            log.error("获取推荐表单失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    @GetMapping("/hot")
    @Operation(summary = "热门表单")
    public R<List<FormMarketVO>> hot(@RequestParam(defaultValue = "10") Integer limit) {
        try {
            return R.ok(formMarketService.getHotForms(limit));
        } catch (Exception e) {
            log.error("获取热门表单失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }
}
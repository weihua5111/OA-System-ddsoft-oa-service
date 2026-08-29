package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 流程市场/表单市场的"分类"公共接口
 *
 * <p>20260731-陈伟华-统一改用 sys_app_classify 作为分类数据源（来自分类管理 /app-classify 的业务类型），
 *  覆盖之前字典 / custom 表的实现。</p>
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/flow/category")
@Tag(name = "流程市场-分类", description = "市场分类数据（来自 sys_app_classify）")
public class FlowMarketCategoryController {

    @Autowired(required = false)
    private RestClient.Builder restClientBuilder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 流程市场分类列表
     *
     * @param authorization Authorization 头（Bearer xxx）
     * @param businessType  业务类型，如 process / form / app_market / info 等
     * @return 一级启用的分类扁平列表
     */
    @SaCheckLogin
    @GetMapping("/market")
    @Operation(summary = "市场分类列表（来自 sys_app_classify）")
    public R<List<Map<String, Object>>> marketCategory(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(value = "businessType", defaultValue = "process") String businessType) {
        try {
            return R.ok(loadTopLevelClassifies(authorization, businessType));
        } catch (Exception e) {
            log.error("加载流程市场分类失败: businessType={}", businessType, e);
            return R.fail("加载失败：" + e.getMessage());
        }
    }

    /**
     * 调 /sys/appClassify/list，过滤指定 businessType 的一级启用分类
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> loadTopLevelClassifies(String authorization, String businessType) {
        if (restClientBuilder == null) {
            log.warn("[flow/category/market] RestClient.Builder 未注入，回退到空列表");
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
                log.warn("[flow/category/market] 上游返回非 200: {}", body);
                return Collections.emptyList();
            }
            List<Map<String, Object>> raw = (List<Map<String, Object>>) resp.get("data");
            if (raw == null) return Collections.emptyList();

            List<Map<String, Object>> result = new ArrayList<>(raw.size());
            for (Map<String, Object> item : raw) {
                String itemBusinessType = Objects.toString(item.get("businessType"), "");
                Integer level = toInt(item.get("level"));
                Integer status = toInt(item.get("status"));

                // 业务类型不匹配直接跳过
                if (businessType != null && !businessType.isBlank()
                        && !businessType.equalsIgnoreCase(itemBusinessType)) {
                    continue;
                }
                if (level == null || level != 1) continue;
                if (status == null || status != 1) continue;

                Map<String, Object> vo = new java.util.LinkedHashMap<>();
                Object idObj = item.get("id");
                vo.put("id", idObj);
                vo.put("value", idObj == null ? null : idObj.toString());
                vo.put("name", Objects.toString(item.get("name"), ""));
                vo.put("code", Objects.toString(item.get("code"), ""));
                vo.put("icon", Objects.toString(item.get("icon"), ""));
                vo.put("sort", toInt(item.get("sort")));
                vo.put("businessType", itemBusinessType);
                result.add(vo);
            }
            // 按 sort 升序
            result.sort((a, b) -> {
                Object sa = a.get("sort");
                Object sb = b.get("sort");
                int ia = sa == null ? 0 : (sa instanceof Number n ? n.intValue() : 0);
                int ib = sb == null ? 0 : (sb instanceof Number n ? n.intValue() : 0);
                return Integer.compare(ia, ib);
            });
            return result;
        } catch (Exception e) {
            log.warn("[flow/category/market] 调 /sys/appClassify/list 失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private static Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(o.toString().trim()); }
        catch (NumberFormatException e) { return null; }
    }
}

package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F0OperationDTOs.ApiKeyRow;
import org.flowengine.asset.application.dto.F0OperationDTOs.IntegrationSaveDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.StatusDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.WebhookResultDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.WebhookSaveDTO;
import org.flowengine.asset.application.service.OpenApiAppService;
import org.flowengine.asset.application.vo.F0OperationVOs.WebhookResultVO;
import org.flowengine.asset.application.vo.ApiCallLogVO;
import org.flowengine.asset.application.vo.ApiKeyVO;
import org.flowengine.asset.application.vo.IntegrationConfigVO;
import org.flowengine.asset.application.vo.WebhookSubVO;
import org.flowengine.asset.domain.model.query.ApiCallLogQuery;
import org.flowengine.asset.domain.model.query.ApiKeyQuery;
import org.flowengine.asset.domain.model.query.IntegrationConfigQuery;
import org.flowengine.asset.domain.model.query.WebhookSubQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * F0-1 开放集成后台管理（6+ 端点）。与 /asset/open/v1/* 外部 API 分开：
 * 这里全部要求登录态与权限码，密钥明文只在创建响应出现一次。
 */
@SaCheckLogin
@RestController("assetOpenApiManageController")
@RequestMapping("/asset/open")
@RequiredArgsConstructor
public class OpenApiManageController {

    private final OpenApiAppService service;

    @SaCheckPermission("asset:openApi:list")
    @GetMapping("/api-key/page")
    public R<PageResult<ApiKeyVO>> keyPage(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "20") int pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String status) {
        return R.ok(service.keyPage(AssetContextFactory.current(), pageNum, pageSize, new ApiKeyQuery(keyword, status)));
    }

    @SaCheckPermission("asset:openApi:add")
    @PostMapping("/api-key")
    public R<Map<String, String>> createKey(@RequestBody ApiKeyRow dto) {
        var created = service.createKey(AssetContextFactory.current(), dto);
        return R.ok(Map.of("id", created.id(), "accessKey", created.accessKey(), "secretPlain", created.secretPlain()));
    }

    @SaCheckPermission("asset:openApi:edit")
    @PutMapping("/api-key/{id}/status")
    public R<ApiKeyVO> keyStatus(@PathVariable String id, @RequestBody StatusDTO dto) {
        return R.ok(service.changeKeyStatus(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:openApi:remove")
    @DeleteMapping("/api-key/{id}")
    public R<Void> removeKey(@PathVariable String id) {
        service.removeKey(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:openApi:list")
    @GetMapping("/webhook/page")
    public R<PageResult<WebhookSubVO>> webhookPage(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "20") int pageSize,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String status) {
        return R.ok(service.webhookPage(AssetContextFactory.current(), pageNum, pageSize, new WebhookSubQuery(keyword, status)));
    }

    @SaCheckPermission("asset:openApi:add")
    @PostMapping("/webhook")
    public R<WebhookSubVO> createWebhook(@RequestBody WebhookSaveDTO dto) {
        return R.ok(service.createWebhook(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:openApi:edit")
    @PutMapping("/webhook/{id}/status")
    public R<WebhookSubVO> webhookStatus(@PathVariable String id, @RequestBody StatusDTO dto) {
        return R.ok(service.changeWebhookStatus(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:openApi:push")
    @PostMapping("/webhook/push")
    public R<WebhookResultVO> push(@RequestBody WebhookResultDTO dto) {
        return R.ok(service.push(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:openApi:list")
    @GetMapping("/log/page")
    public R<PageResult<ApiCallLogVO>> logPage(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String accessKey,
                                               @RequestParam(required = false) String successFlag) {
        return R.ok(service.logPage(AssetContextFactory.current(), pageNum, pageSize,
                new ApiCallLogQuery(keyword, accessKey, successFlag)));
    }

    @SaCheckPermission("asset:openApi:list")
    @GetMapping("/config/page")
    public R<PageResult<IntegrationConfigVO>> configPage(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "20") int pageSize,
                                                         @RequestParam(required = false) String keyword,
                                                         @RequestParam(required = false) String integrationType,
                                                         @RequestParam(required = false) String status) {
        return R.ok(service.configPage(AssetContextFactory.current(), pageNum, pageSize,
                new IntegrationConfigQuery(keyword, integrationType, status)));
    }

    @SaCheckPermission("asset:openApi:add")
    @PostMapping("/config")
    public R<IntegrationConfigVO> saveConfig(@RequestBody IntegrationSaveDTO dto) {
        return R.ok(service.saveConfig(AssetContextFactory.current(), dto));
    }
}

package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.BillSaveDTO;
import org.flowengine.asset.application.service.AssetQueryAppService;
import org.flowengine.asset.application.service.BillAppService;
import org.flowengine.asset.application.service.OpenApiAppService;
import org.flowengine.asset.application.service.OpenApiAppService.AuthResult;
import org.flowengine.asset.application.service.AssetIds;
import org.flowengine.asset.application.vo.AssetInfoVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.query.AssetInfoQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * F0-1 对外开放 REST API（/asset/open/v1/*）。
 *
 * <p>为什么方法级 @SaIgnore：外部系统用 API Key 而非用户登录态调用，必须绕过全局登录拦截器，
 * 改由本控制器逐方法做 API Key 鉴权 + 调用审计；每个端点都先 authenticate 成功才放行。
 * 无 Key / 错误 Key 一律返回 HTTP 401，不进入业务服务。
 */
@RestController("assetOpenV1Controller")
@RequestMapping("/asset/open/v1")
@RequiredArgsConstructor
public class AssetOpenV1Controller {

    private static final String KEY_HEADER = "X-Api-Key";
    private static final String SECRET_HEADER = "X-Api-Secret";

    private final OpenApiAppService openApiAppService;
    private final AssetQueryAppService assetQuery;
    private final BillAppService billAppService;

    @SaIgnore
    @GetMapping("/assets")
    public R<PageResult<AssetInfoVO>> assets(@RequestHeader(value = KEY_HEADER, required = false) String key,
                                             @RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                             @RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "20") int pageSize,
                                             @RequestParam(required = false) String keyword,
                                             HttpServletResponse response) {
        long start = System.currentTimeMillis();
        try {
            AuthResult auth = auth(key, secret);
            openApiAppService.assertScopeOnce(auth, "asset.read");
            PageResult<AssetInfoVO> result = assetQuery.page(ctx(auth), pageNum, pageSize,
                    new AssetInfoQuery(keyword, null, null, null, null, null, null, null, null, List.of(), List.of()));
            audit(auth, "/asset/open/v1/assets", "GET", keyword, 200, start, true, null);
            return R.ok(result);
        } catch (RuntimeException e) {
            auditAndFail(response, key, "/asset/open/v1/assets", "GET", keyword, start, e);
            return R.fail(e.getMessage());
        }
    }

    @SaIgnore
    @GetMapping("/assets/{id}")
    public R<AssetInfoVO> assetDetail(@RequestHeader(value = KEY_HEADER, required = false) String key,
                                      @RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                      @PathVariable String id, HttpServletResponse response) {
        long start = System.currentTimeMillis();
        try {
            AuthResult auth = auth(key, secret);
            openApiAppService.assertScopeOnce(auth, "asset.read");
            AssetInfoVO result = assetQuery.detail(ctx(auth), id);
            audit(auth, "/asset/open/v1/assets/" + id, "GET", id, 200, start, true, null);
            return R.ok(result);
        } catch (RuntimeException e) {
            auditAndFail(response, key, "/asset/open/v1/assets/" + id, "GET", id, start, e);
            return R.fail(e.getMessage());
        }
    }

    @SaIgnore
    @PostMapping("/bills")
    public R<BillVO> createBill(@RequestHeader(value = KEY_HEADER, required = false) String key,
                                @RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                @RequestBody BillSaveDTO dto, HttpServletResponse response) {
        long start = System.currentTimeMillis();
        try {
            AuthResult auth = auth(key, secret);
            openApiAppService.assertScopeOnce(auth, "bill.write");
            BillVO result = billAppService.create(ctx(auth), applyApplicant(dto, auth));
            audit(auth, "/asset/open/v1/bills", "POST", dto.title(), 200, start, true, null);
            return R.ok(result);
        } catch (RuntimeException e) {
            auditAndFail(response, key, "/asset/open/v1/bills", "POST", dto == null ? "" : dto.title(), start, e);
            return R.fail(e.getMessage());
        }
    }

    /** 对外创建的单据以 Key 的调用方作为申请人兜底，避免伪造 applicantId 越权。 */
    private BillSaveDTO applyApplicant(BillSaveDTO dto, AuthResult auth) {
        if (dto == null) {
            throw new IllegalArgumentException("[ASSET_001] 请求体不能为空");
        }
        Long applicant = AssetIds.parseOptional(auth.keyId());
        return new BillSaveDTO(dto.billNo(), dto.billType(), dto.title(),
                String.valueOf(applicant), "API:" + auth.keyId(), dto.deptId(), dto.deptName(),
                dto.reason(), dto.expectedDate(), dto.remark(), dto.items());
    }

    private AuthResult auth(String key, String secret) {
        if (key == null || key.isBlank() || secret == null || secret.isBlank()) {
            throw new org.flowengine.common.core.exception.ServiceException("[ASSET_011] 401 缺少 API Key 或密钥");
        }
        return openApiAppService.authenticate(key, secret);
    }

    private AssetContext ctx(AuthResult auth) {
        return AssetContext.of(auth.tenantId(), AssetIds.parseOptional(auth.keyId()), true);
    }

    private void audit(AuthResult auth, String path, String method, String params,
                       int code, long start, boolean success, String error) {
        openApiAppService.recordCall(auth.tenantId(), extractKey(auth), path, method,
                ServletUtils.getClientIP(), params, code, System.currentTimeMillis() - start, success, error);
    }

    /** keyId 与 accessKey 不同，审计要记 accessKey，这里从请求头补取。 */
    private String extractKey(AuthResult auth) {
        String header = ServletUtils.getRequest().getHeader(KEY_HEADER);
        return header == null ? auth.keyId() : header;
    }

    private void auditAndFail(HttpServletResponse response, String key, String path, String method,
                              String params, long start, RuntimeException e) {
        String tenant = org.flowengine.asset.application.service.F0Crypto.tenantOf(key);
        boolean authError = e.getMessage() != null && e.getMessage().contains("401");
        int code = authError ? 401 : 500;
        openApiAppService.recordCall(tenant == null ? "0" : tenant, key == null ? "" : key,
                path, method, ServletUtils.getClientIP(), params, code,
                System.currentTimeMillis() - start, false, e.getMessage());
        if (authError) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        }
    }
}

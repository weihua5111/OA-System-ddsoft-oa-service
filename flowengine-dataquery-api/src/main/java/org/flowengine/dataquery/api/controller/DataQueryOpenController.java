package org.flowengine.dataquery.api.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.dataquery.application.cmd.OpenQueryCmd;
import org.flowengine.dataquery.application.dto.OpenConfigVO;
import org.flowengine.dataquery.application.dto.QueryResultVO;
import org.flowengine.dataquery.application.service.DataQueryOpenService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开查询页接口（免登录）。
 *
 * <p>20261116-chenweihua：类级 @SaIgnore + 逐方法 @SaIgnore（规范 §9 要求两处口径一致，
 * 只写类级会被后续「按方法鉴权」的改造悄悄打开缺口）。已登记 docs/WhitelistEndpoints.md。
 *
 * <p>返回值一律 R，业务状态用 code 表达（1001 次数用完 / 1002 已过期 / 1003 已停用 /
 * 1006 需登录），**不用 HTTP 401**：401 会被前端请求层当作令牌失效而清登录态、跳登录页，
 * 用户就看不到「查询次数已用完」这句提示了。
 */
@RestController("dataQueryOpenController")
@RequestMapping("/data-query/open")
@RequiredArgsConstructor
public class DataQueryOpenController {

    private final DataQueryOpenService openService;

    @SaIgnore
    @GetMapping("/{code}")
    public R<OpenConfigVO> config(@PathVariable String code) {
        return R.ok(openService.config(code, currentUserId(), ServletUtils.getClientIP()));
    }

    @SaIgnore
    @PostMapping("/{code}/query")
    public R<QueryResultVO> query(@PathVariable String code, @RequestBody(required = false) OpenQueryCmd cmd) {
        return R.ok(openService.query(code,
                cmd == null ? null : cmd.conditions(),
                currentUserId(),
                ServletUtils.getClientIP()));
    }

    /** 有登录态就按账号计次，没有就按 IP —— 取值异常一律按未登录处理，不能因此 500 */
    private Long currentUserId() {
        try {
            return LoginHelper.isLogin() ? LoginHelper.getUserId() : null;
        } catch (Exception e) {
            return null;
        }
    }
}

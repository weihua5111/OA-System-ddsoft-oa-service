package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.meeting.application.dto.SigninDTO;
import org.flowengine.meeting.application.service.SigninAppService;
import org.flowengine.meeting.application.vo.SigninCheckVO;
import org.flowengine.meeting.application.vo.SigninVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 签到接口。扫码落地页无 OA 会话，check 与 signin 用 @SaIgnore 匿名放行；
 * 签到码即访问凭据，signin 在应用层强制校验，放行不等于无鉴权。signin-code/list 属管理端，保持登录态。
 */
@RestController("meetingSigninController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class SigninController {

    private final SigninAppService signinAppService;

    @SaIgnore
    @GetMapping("/signin/check")
    public R<SigninCheckVO> check(@RequestParam Long meetingId, @RequestParam String code) {
        return R.ok(signinAppService.check(meetingId, code));
    }

    @GetMapping("/{id}/signin-code")
    public R<Map<String, String>> signinCode(@PathVariable Long id) {
        return R.ok(Map.of("code", signinAppService.signinCode(id)));
    }

    @SaIgnore
    @PostMapping("/{id}/signin")
    public R<SigninVO> signin(@PathVariable Long id, @RequestBody SigninDTO dto) {
        return R.ok(signinAppService.signin(id, dto));
    }

    @GetMapping("/{id}/signins")
    public R<List<SigninVO>> list(@PathVariable Long id) {
        return R.ok(signinAppService.list(id));
    }
}

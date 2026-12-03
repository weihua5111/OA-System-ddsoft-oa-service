package org.flowengine.system.controller.system;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.vo.SysSocialVo;
import org.flowengine.system.service.ISysSocialService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 社会化关系
 *
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/social")
@SaCheckLogin
public class SysSocialController extends BaseController {

    private final ISysSocialService socialUserService;

    /**
     * 查询社会化关系列表
     *
     * <p>：本接口把当前登录用户自己的第三方绑定记录整份下发，
     * 而 {@link SysSocialVo} 携带的是一整套 OAuth 凭据 ——
     * {@code accessToken} / {@code refreshToken} / {@code idToken} / {@code oauthToken}
     * / {@code oauthTokenSecret} / {@code accessCode} / {@code code} / {@code macKey}。
     * 其中 refreshToken / oauthTokenSecret 属长期有效凭据，一旦经由前端日志、XSS、
     * 录屏或浏览器开发者工具外流，攻击者即可长期冒充用户在对应第三方平台操作。</p>
     *
     * <p>为什么可以安全置空（逐条核过，不是推测）：
     * <ol>
     *   <li>本控制器只有这一个响应端点，{@code SysSocial} 没有任何「编辑/更新」端点，
     *       前端拿不到回传链路，不存在「读出来再原样写回去」的覆盖风险；</li>
     *   <li>唯一另一处使用方 {@code AuthController#unlockSocial} 只读 {@code getId()} 做归属校验
     *       （见 {@code R2-E} 修复），不碰任何令牌；</li>
     *   <li>全仓 grep 确认没有业务逻辑从 {@code SysSocialVo} 读取令牌字段 ——
     *       命中的 {@code getAccessToken()} 全部属于社交 SDK 的 {@code AuthToken}，是另一个类；</li>
     *   <li>前端 {@code social-card.vue} 只渲染 {@code avatar} / {@code nickName}
     *       / {@code createTime} / {@code id} / {@code source}，置空对界面完全不可见。</li>
     * </ol>
     * 保留身份类字段（openId / unionId / userName / email / avatar / scope / tokenType /
     * expireIn / macAlgorithm）——它们是展示资料，不是凭据。</p>
     */
    @GetMapping("/list")
    public R<List<SysSocialVo>> list() {
        List<SysSocialVo> socialList = socialUserService.queryListByUserId(LoginHelper.getUserId());
        if (socialList != null) {
            socialList.forEach(this::maskOauthCredentials);
        }
        return R.ok(socialList);
    }

    /**
     * 置空第三方授权凭据（只清凭据，保留身份展示字段）。
     *
     * <p>用「保留键、置空值」而非删字段：不动 VO 结构、不动前端 typings，
     * JSON 里这些键仍在（值为 null），任何按字段名消费的老代码都能拿到 null 而不是
     * {@code undefined}，避免出现解析层 NPE。</p>
     */
    private void maskOauthCredentials(SysSocialVo vo) {
        vo.setAccessToken(null);
        vo.setRefreshToken(null);
        vo.setIdToken(null);
        vo.setOauthToken(null);
        vo.setOauthTokenSecret(null);
        vo.setAccessCode(null);
        vo.setCode(null);
        vo.setMacKey(null);
    }

}

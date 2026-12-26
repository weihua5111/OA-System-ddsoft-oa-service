package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.AiCompatActionPort; import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap; import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/ai-compat")
public class AiCompatController {
    private final AiCompatActionPort port;
    @SaCheckPermission("system:config:list") @GetMapping("/features") public R<List<Map<String,Object>>> features(){return R.ok(port.features());}
    @SaCheckPermission("system:config:list") @GetMapping("/regression") public R<Map<String,Object>> regression(){return R.ok(port.regression());}
    /**
     * 兼容路由 + 内核委派。请求体除 feature / correlationId 外的字段作为委派 payload：
     * payload.execute=true 时才真实执行内核动作（服务层额外要求 system:config:edit），默认 dry-run。
     */
    @SaCheckPermission("system:config:list") @PostMapping("/route") public R<Map<String,Object>> route(@RequestBody Map<String,Object> b){
        Map<String,Object> body = b == null ? Map.of() : b;
        Map<String,Object> payload = new LinkedHashMap<>(body);
        payload.remove("feature"); payload.remove("correlationId");
        return R.ok(port.routeLegacy(str(body.get("feature")), str(body.get("correlationId")), payload));
    }
    private String str(Object o){return o==null?null:String.valueOf(o);}
}

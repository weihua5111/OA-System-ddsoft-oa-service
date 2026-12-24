package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.AiCompatActionPort; import org.springframework.web.bind.annotation.*;
import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/ai-compat")
public class AiCompatController {
    private final AiCompatActionPort port;
    @SaCheckPermission("system:config:list") @GetMapping("/features") public R<List<Map<String,Object>>> features(){return R.ok(port.features());}
    @SaCheckPermission("system:config:list") @GetMapping("/regression") public R<Map<String,Object>> regression(){return R.ok(port.regression());}
    @SaCheckPermission("system:config:list") @PostMapping("/route") public R<Map<String,Object>> route(@RequestBody Map<String,Object> b){return R.ok(port.routeLegacy(str(b.get("feature")),str(b.get("correlationId"))));}
    private String str(Object o){return o==null?null:String.valueOf(o);}
}

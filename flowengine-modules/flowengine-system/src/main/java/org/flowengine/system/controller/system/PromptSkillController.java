package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.PromptSkillActionPort; import org.springframework.web.bind.annotation.*;
import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/prompt-skills")
public class PromptSkillController {
    private final PromptSkillActionPort port;
    @SaCheckPermission("system:config:edit") @PostMapping public R<Map<String,Object>> register(@RequestBody Map<String,Object> b){return R.ok(port.register(b));}
    @SaCheckPermission("system:config:edit") @PostMapping("/{code}/{version}/eval") public R<Map<String,Object>> eval(@PathVariable String code,@PathVariable String version,@RequestBody Map<String,Object> b){
        Object runId = b.get("evalRunId");
        if (runId != null && !String.valueOf(runId).isBlank()) {
            return R.ok(port.submitEval(code, version, Long.valueOf(String.valueOf(runId))));
        }
        // 旧入口（调用方自报 score）已废止：服务层会显式拒绝并要求提交真实评测运行 evalRunId。
        return R.ok(port.submitEval(code,version,b.get("score")==null?0.0:Double.valueOf(String.valueOf(b.get("score")))));
    }
    @SaCheckPermission("system:config:edit") @PostMapping("/{code}/{version}/approve") public R<Map<String,Object>> approve(@PathVariable String code,@PathVariable String version){return R.ok(port.approve(code,version));}
    @SaCheckPermission("system:config:edit") @PostMapping("/{code}/{version}/gray") public R<Map<String,Object>> gray(@PathVariable String code,@PathVariable String version,@RequestBody Map<String,Object> b){return R.ok(port.gray(code,version,b.get("percent")==null?10:Integer.valueOf(String.valueOf(b.get("percent")))));}
    @SaCheckPermission("system:config:edit") @PostMapping("/{code}/rollback") public R<Map<String,Object>> rollback(@PathVariable String code,@RequestParam String toVersion){return R.ok(port.rollback(code,toVersion));}
    @SaCheckPermission("system:config:list") @GetMapping("/{code}/resolve") public R<Map<String,Object>> resolve(@PathVariable String code,@RequestParam(required=false) String bucketKey){return R.ok(port.resolve(code,bucketKey));}
    @SaCheckPermission("system:config:list") @GetMapping("/versions") public R<List<Map<String,Object>>> versions(@RequestParam(required=false) String code){return R.ok(port.versions(code));}
}

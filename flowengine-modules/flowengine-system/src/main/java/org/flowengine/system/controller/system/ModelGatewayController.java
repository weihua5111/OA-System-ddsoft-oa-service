package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.ModelGatewayActionPort; import org.springframework.web.bind.annotation.*;
import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/model-gateway")
public class ModelGatewayController {
    private final ModelGatewayActionPort port;
    @SaCheckPermission("system:config:edit") @PostMapping("/endpoints") public R<Map<String,Object>> register(@RequestBody Map<String,Object> b){return R.ok(port.registerEndpoint(b));}
    @SaCheckPermission("system:config:list") @GetMapping("/endpoints") public R<List<Map<String,Object>>> list(){return R.ok(port.endpoints());}
    @SaCheckPermission("system:config:list") @PostMapping("/route") public R<Map<String,Object>> route(@RequestBody Map<String,Object> b){return R.ok(port.route(str(b.get("capability")),Boolean.TRUE.equals(b.get("sensitiveData")),str(b.get("requiredRegion"))));}
    @SaCheckPermission("system:config:edit") @PostMapping("/invoke") public R<Map<String,Object>> invoke(@RequestBody Map<String,Object> b){return R.ok(port.invoke(b));}
    @SaCheckPermission("system:config:list") @GetMapping("/usage") public R<Map<String,Object>> usage(@RequestParam(required=false) String agentCode,@RequestParam(required=false) Long taskId){return R.ok(port.usageSummary(agentCode,taskId));}
    @SaCheckPermission("system:config:list") @GetMapping("/decisions/replay") public R<Map<String,Object>> replayDecision(@RequestParam String correlationId){return R.ok(port.replayDecision(correlationId));}
    private String str(Object o){return o==null?null:String.valueOf(o);}
}

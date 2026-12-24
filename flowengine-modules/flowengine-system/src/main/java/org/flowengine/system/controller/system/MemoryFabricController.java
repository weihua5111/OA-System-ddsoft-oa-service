package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.MemoryFabricActionPort; import org.springframework.web.bind.annotation.*;
import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/memory")
public class MemoryFabricController {
    private final MemoryFabricActionPort port;
    @SaCheckPermission("system:config:edit") @PostMapping("/entries")
    public R<Map<String,Object>> write(@RequestBody Map<String,Object> body){ return R.ok(port.write(body)); }
    @SaCheckPermission("system:config:list") @GetMapping("/entries")
    public R<List<Map<String,Object>>> search(@RequestParam(required=false) String memoryType,@RequestParam(required=false) String subjectId,@RequestParam(required=false) String query,@RequestParam(required=false) Integer limit){ return R.ok(port.search(memoryType,subjectId,query,limit)); }
    @SaCheckPermission("system:config:edit") @DeleteMapping("/entries/{id}")
    public R<Map<String,Object>> delete(@PathVariable Long id){ return R.ok(port.delete(id)); }
    @SaCheckPermission("system:config:list") @GetMapping("/entries/{id}/audit")
    public R<List<Map<String,Object>>> audit(@PathVariable Long id){ return R.ok(port.audit(id)); }
    @SaCheckPermission("system:config:list") @GetMapping("/context-graph")
    public R<Map<String,Object>> graph(@RequestParam(required=false) String subjectId,@RequestParam(required=false) String query,@RequestParam(required=false) Integer budgetTokens){ return R.ok(port.contextGraph(subjectId,query,budgetTokens)); }
}

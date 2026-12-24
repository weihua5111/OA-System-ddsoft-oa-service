package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.KnowledgeActionPort; import org.springframework.web.bind.annotation.*;
import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/knowledge")
public class KnowledgeRagController {
    private final KnowledgeActionPort port;
    @SaCheckPermission("system:config:edit") @PostMapping("/docs") public R<Map<String,Object>> upload(@RequestBody Map<String,Object> b){return R.ok(port.upload(b));}
    @SaCheckPermission("system:config:edit") @PutMapping("/docs/{id}") public R<Map<String,Object>> update(@PathVariable Long id,@RequestBody Map<String,Object> b){return R.ok(port.update(id,b));}
    @SaCheckPermission("system:config:edit") @PostMapping("/docs/{id}/review") public R<Map<String,Object>> review(@PathVariable Long id,@RequestParam(defaultValue="true") boolean approve){return R.ok(port.review(id,approve));}
    @SaCheckPermission("system:config:edit") @PostMapping("/docs/{id}/publish") public R<Map<String,Object>> publish(@PathVariable Long id){return R.ok(port.publish(id));}
    @SaCheckPermission("system:config:edit") @PostMapping("/docs/{id}/rollback") public R<Map<String,Object>> rollback(@PathVariable Long id,@RequestParam Integer toVersion){return R.ok(port.rollback(id,toVersion));}
    @SaCheckPermission("system:config:list") @GetMapping("/docs") public R<List<Map<String,Object>>> docs(@RequestParam(required=false) String status){return R.ok(port.documents(status));}
    @SaCheckPermission("system:config:list") @GetMapping("/search") public R<Map<String,Object>> search(@RequestParam String query,@RequestParam(required=false) Integer limit){return R.ok(port.search(query,limit));}
    @SaCheckPermission("system:config:list") @GetMapping("/ask") public R<Map<String,Object>> ask(@RequestParam String query){return R.ok(port.ask(query));}
    @SaCheckPermission("system:config:list") @GetMapping("/cache/stats") public R<Map<String,Object>> stats(){return R.ok(port.cacheStats());}
    @SaCheckPermission("system:config:list") @PostMapping("/injection/check") public R<Map<String,Object>> inj(@RequestBody Map<String,Object> b){return R.ok(port.injectionCheck(b.get("text")==null?null:String.valueOf(b.get("text"))));}
}


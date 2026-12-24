package org.flowengine.system.controller.system;
import cn.dev33.satoken.annotation.SaCheckPermission; import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R; import org.flowengine.system.service.UiSchemaActionPort; import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime; import java.util.List; import java.util.Map;
@RequiredArgsConstructor @RestController @RequestMapping("/ui-schema")
public class UiSchemaController {
    private final UiSchemaActionPort port;
    @SaCheckPermission("system:config:list") @PostMapping("/validate") public R<Map<String,Object>> validate(@RequestBody Map<String,Object> schema){return R.ok(port.validateSchema(schema));}
    @SaCheckPermission("system:config:list") @PostMapping("/generate") public R<Map<String,Object>> generate(@RequestBody Map<String,Object> b){return R.ok(port.generate(str(b.get("intent")),str(b.get("taskType"))));}
    @SaCheckPermission("system:config:edit") @PostMapping("/views") public R<Map<String,Object>> save(@RequestBody Map<String,Object> b){@SuppressWarnings("unchecked") Map<String,Object> s=b.get("schema") instanceof Map<?,?> m?(Map<String,Object>)m:Map.of(); return R.ok(port.save(str(b.get("name")),s,Boolean.TRUE.equals(b.get("publish"))));}
    @SaCheckPermission("system:config:edit") @PutMapping("/views/{id}") public R<Map<String,Object>> update(@PathVariable Long id,@RequestBody Map<String,Object> b){@SuppressWarnings("unchecked") Map<String,Object> s=b.get("schema") instanceof Map<?,?> m?(Map<String,Object>)m:Map.of(); return R.ok(port.update(id,s,Boolean.TRUE.equals(b.get("publish"))));}
    @SaCheckPermission("system:config:edit") @PostMapping("/views/{id}/pin") public R<Map<String,Object>> pin(@PathVariable Long id){return R.ok(port.pin(id));}
    @SaCheckPermission("system:config:edit") @PostMapping("/views/{id}/share") public R<Map<String,Object>> share(@PathVariable Long id,@RequestBody Map<String,Object> b){@SuppressWarnings("unchecked") Map<String,Object> acl=b.get("acl") instanceof Map<?,?> m?(Map<String,Object>)m:Map.of(); LocalDateTime exp=b.get("expiresAt")==null?null:LocalDateTime.parse(String.valueOf(b.get("expiresAt"))); return R.ok(port.share(id,acl,exp));}
    @SaCheckPermission("system:config:edit") @PostMapping("/views/{id}/revoke") public R<Map<String,Object>> revoke(@PathVariable Long id){return R.ok(port.revokeShare(id));}
    @SaCheckPermission("system:config:list") @GetMapping("/shared/{token}") public R<Map<String,Object>> shared(@PathVariable String token){return R.ok(port.resolveShared(token));}
    @SaCheckPermission("system:config:list") @GetMapping("/views") public R<List<Map<String,Object>>> views(){return R.ok(port.views());}
    private String str(Object o){return o==null?null:String.valueOf(o);}
}

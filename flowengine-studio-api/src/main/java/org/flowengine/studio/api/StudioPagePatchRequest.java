package org.flowengine.studio.api;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * 页面按 id 差分保存（方案 (b)）的请求体。
 * <p>
 * 与前端 buildNodePatch 契约对齐：`upserts` 是新增 + 字段有变的完整节点，
 * `deletes` 是被删节点 id。`id`/`revision` 沿用乐观锁口径（前端发字符串 id，服务端转 Long）。
 * <p>
 * 用 `List<JsonNode>` 承载 upserts 让 Jackson 原样绑定任意结构的节点对象，
 * 后端无需自己解析节点形状 —— 合入逻辑只关心每个节点是否带 id。
 * <p>
 * `view` 是可选视口 {x,y,zoom}：视口提交去重后 pan/zoom 不触发保存，
 * 视口有变时随 patch 带上新值，避免服务端保留旧视口；不传则不动顶层 view。
 * 旧客户端不发该字段，语义不变。20261006-chenweihua
 *
 * @author chenweihua
 */
public class StudioPagePatchRequest {

    private String id;
    private Integer revision;
    private List<JsonNode> upserts;
    private List<String> deletes;
    private JsonNode view;

    public JsonNode getView() {
        return view;
    }

    public void setView(JsonNode view) {
        this.view = view;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Integer getRevision() {
        return revision;
    }

    public void setRevision(Integer revision) {
        this.revision = revision;
    }

    public List<JsonNode> getUpserts() {
        return upserts;
    }

    public void setUpserts(List<JsonNode> upserts) {
        this.upserts = upserts;
    }

    public List<String> getDeletes() {
        return deletes;
    }

    public void setDeletes(List<String> deletes) {
        this.deletes = deletes;
    }
}

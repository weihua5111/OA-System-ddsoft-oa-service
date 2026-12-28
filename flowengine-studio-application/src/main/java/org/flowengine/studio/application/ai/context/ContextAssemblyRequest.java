package org.flowengine.studio.application.ai.context;

import java.util.List;

/**
 * 上下文装配请求：用户指令（检索关键词）+ Catalog 分组 + Block 分类 + 页面内容 + 选区上下文。
 * 所有字段可空，规范化后空值等价于空串/空列表，保证同一请求多次装配结果一致。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public record ContextAssemblyRequest(
        String query,
        List<String> catalogGroups,
        String blockCategory,
        String pageContentJson,
        List<String> selectedNodeIds,
        String selectionContextJson
) {

    public ContextAssemblyRequest {
        query = query == null ? "" : query.trim();
        catalogGroups = catalogGroups == null ? List.of() : List.copyOf(catalogGroups);
        blockCategory = blockCategory == null ? "" : blockCategory.trim();
        pageContentJson = pageContentJson == null ? "" : pageContentJson;
        selectedNodeIds = selectedNodeIds == null ? List.of() : List.copyOf(selectedNodeIds);
        selectionContextJson = selectionContextJson == null ? "" : selectionContextJson;
    }

    public static ContextAssemblyRequest query(String query) {
        return new ContextAssemblyRequest(query, List.of(), "", "", List.of(), "");
    }

    public static ContextAssemblyRequest forPageEdit(String query, String pageContentJson,
                                                     List<String> selectedNodeIds, String selectionContextJson) {
        return new ContextAssemblyRequest(query, List.of(), "", pageContentJson, selectedNodeIds, selectionContextJson);
    }

    public ContextAssemblyRequest withCatalogGroups(List<String> groups) {
        return new ContextAssemblyRequest(query, groups, blockCategory, pageContentJson, selectedNodeIds,
                selectionContextJson);
    }

    public ContextAssemblyRequest withBlockCategory(String category) {
        return new ContextAssemblyRequest(query, catalogGroups, category, pageContentJson, selectedNodeIds,
                selectionContextJson);
    }
}

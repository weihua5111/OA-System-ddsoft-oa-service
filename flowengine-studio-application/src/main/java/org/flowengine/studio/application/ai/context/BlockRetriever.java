package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Block 模板库检索器：从版本化快照 {@code spec/studio/blocks/v1/blocks.json}
 * （由前端 {@code scripts/studio/export-block-library.ts} 导出）按关键词/分类返回确定性 Block 摘要
 * （id/名称/分类/依赖类型/适用场景），并可在字符预算内渲染。
 * <p>
 * 快照缺失或损坏时优雅降级为空集（{@link #snapshotAvailable()} 为 false），不阻断上下文装配。
 * 路径解析优先级：显式 {@code blocksSnapshotPath} 配置 → JVM 系统属性 {@code studio.ai.blocks-path}
 * → 环境变量 {@code STUDIO_BLOCKS_PATH} → 从 {@code user.dir} 逐级向上查找相对路径。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public final class BlockRetriever {

    public static final String SNAPSHOT_RELATIVE_PATH = "spec/studio/blocks/v1/blocks.json";
    public static final String PATH_PROPERTY = "studio.ai.blocks-path";
    public static final String PATH_ENV = "STUDIO_BLOCKS_PATH";
    public static final String SUPPORTED_SCHEMA_VERSION = "studio.blocks/v1";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_WHEN_TO_USE_CHARS = 90;
    private static final int MAX_PROMPT_HINT_CHARS = 120;

    private final List<BlockSummary> blocks;
    private final boolean snapshotAvailable;
    private final String source;

    private BlockRetriever(List<BlockSummary> blocks, boolean snapshotAvailable, String source) {
        this.blocks = blocks == null ? List.of() : List.copyOf(blocks);
        this.snapshotAvailable = snapshotAvailable;
        this.source = source == null ? "" : source;
    }

    public static BlockRetriever empty() {
        return new BlockRetriever(List.of(), false, "EMPTY_MISSING");
    }

    /** 测试/调用方显式提供 Block 列表。 */
    public static BlockRetriever of(List<BlockSummary> blocks) {
        return new BlockRetriever(blocks, blocks != null, "INLINE");
    }

    /** 按配置/系统属性/环境变量/逐级向上查找加载快照；缺失或损坏一律降级为空集。 */
    public static BlockRetriever loadDefault(ContextProperties properties) {
        Path explicit = null;
        String candidate = null;
        if (properties != null && properties.getBlocksSnapshotPath() != null
                && !properties.getBlocksSnapshotPath().isBlank()) {
            candidate = properties.getBlocksSnapshotPath().trim();
        } else if (System.getProperty(PATH_PROPERTY) != null && !System.getProperty(PATH_PROPERTY).isBlank()) {
            candidate = System.getProperty(PATH_PROPERTY).trim();
        } else if (System.getenv(PATH_ENV) != null && !System.getenv(PATH_ENV).isBlank()) {
            candidate = System.getenv(PATH_ENV).trim();
        }
        if (candidate != null) {
            explicit = Paths.get(candidate).toAbsolutePath().normalize();
            if (!Files.isRegularFile(explicit)) {
                return new BlockRetriever(List.of(), false, "EMPTY_MISSING_EXPLICIT");
            }
            return load(explicit);
        }
        Path found = findUpward();
        if (found == null) {
            return empty();
        }
        return load(found);
    }

    /** 加载指定快照文件；不存在或非法时降级为空集。 */
    public static BlockRetriever load(Path snapshotPath) {
        if (snapshotPath == null || !Files.isRegularFile(snapshotPath)) {
            return empty();
        }
        try {
            JsonNode root = MAPPER.readTree(Files.readAllBytes(snapshotPath));
            JsonNode array = root == null ? null : root.get("blocks");
            if (array == null || !array.isArray()) {
                return new BlockRetriever(List.of(), false, "EMPTY_INVALID");
            }
            List<BlockSummary> parsed = new ArrayList<>(array.size());
            Set<String> seen = new LinkedHashSet<>();
            for (JsonNode item : array) {
                if (item == null || !item.isObject()) {
                    continue;
                }
                String id = item.path("id").asText("").trim();
                if (id.isEmpty() || !seen.add(id)) {
                    continue;
                }
                List<String> deps = new ArrayList<>();
                JsonNode depsNode = item.get("dependencies");
                if (depsNode != null && depsNode.isArray()) {
                    for (JsonNode dep : depsNode) {
                        String text = dep.asText("").trim();
                        if (!text.isEmpty()) {
                            deps.add(text);
                        }
                    }
                }
                parsed.add(new BlockSummary(
                        id,
                        item.path("name").asText(""),
                        item.path("description").asText(""),
                        item.path("category").asText(""),
                        deps,
                        item.path("whenToUse").asText(""),
                        item.path("promptHint").asText("")));
            }
            return new BlockRetriever(parsed, true, snapshotPath.toString());
        } catch (Exception e) {
            return new BlockRetriever(List.of(), false, "EMPTY_INVALID");
        }
    }

    private static Path findUpward() {
        String userDir = System.getProperty("user.dir");
        Path cursor = userDir == null || userDir.isBlank()
                ? Paths.get("").toAbsolutePath()
                : Paths.get(userDir).toAbsolutePath().normalize();
        while (cursor != null) {
            Path candidate = cursor.resolve(SNAPSHOT_RELATIVE_PATH).normalize();
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            cursor = cursor.getParent();
        }
        return null;
    }

    public List<BlockSummary> all() {
        return blocks;
    }

    public int size() {
        return blocks.size();
    }

    public boolean snapshotAvailable() {
        return snapshotAvailable;
    }

    public String source() {
        return source;
    }

    /**
     * 关键词/分类检索（OR 语义）：分类精确命中 +40，关键词命中的 id/名称/分类/依赖/说明按权重累加；
     * 结果按 score 降序、id 升序稳定排序，最多返回 limit 条。
     */
    public List<BlockSummary> retrieve(String query, Collection<String> categories, int limit) {
        if (limit <= 0 || blocks.isEmpty()) {
            return List.of();
        }
        Set<String> tokens = ContextText.tokenize(query);
        Set<String> wantedCategories = new LinkedHashSet<>();
        if (categories != null) {
            for (String category : categories) {
                if (category != null && !category.isBlank()) {
                    wantedCategories.add(category.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        if (tokens.isEmpty() && wantedCategories.isEmpty()) {
            return List.of();
        }
        List<Scored> scored = new ArrayList<>();
        for (BlockSummary block : blocks) {
            int score = score(block, tokens, wantedCategories);
            if (score > 0) {
                scored.add(new Scored(block, score));
            }
        }
        scored.sort(Comparator.comparingInt((Scored item) -> -item.score)
                .thenComparing(item -> item.block.id()));
        List<BlockSummary> result = new ArrayList<>(Math.min(limit, scored.size()));
        for (int i = 0; i < scored.size() && i < limit; i++) {
            result.add(scored.get(i).block);
        }
        return List.copyOf(result);
    }

    private static int score(BlockSummary block, Set<String> tokens, Set<String> wantedCategories) {
        String id = block.id().toLowerCase(Locale.ROOT);
        String name = block.name().toLowerCase(Locale.ROOT);
        String category = block.category().toLowerCase(Locale.ROOT);
        StringBuilder deps = new StringBuilder();
        for (String dep : block.dependencies()) {
            deps.append(dep.toLowerCase(Locale.ROOT)).append(' ');
        }
        String text = (block.description() + " " + block.whenToUse() + " " + block.promptHint())
                .toLowerCase(Locale.ROOT);
        int score = 0;
        for (String token : tokens) {
            if (id.contains(token)) {
                score += 30;
            }
            if (name.contains(token)) {
                score += 30;
            }
            if (token.equals(category)) {
                score += 25;
            }
            if (deps.indexOf(token) >= 0) {
                score += 15;
            }
            if (text.contains(token)) {
                score += 8;
            }
        }
        if (wantedCategories.contains(category)) {
            score += 40;
        }
        return score;
    }

    /** 渲染 Block 摘要（预算内按命中顺序稳定前缀拟合，超出时追加裁剪注记）。 */
    public String render(List<BlockSummary> summaries, int budgetChars) {
        if (budgetChars <= 0) {
            throw new IllegalArgumentException("Block 摘要预算必须大于 0: " + budgetChars);
        }
        if (summaries == null || summaries.isEmpty()) {
            return "";
        }
        List<String> lines = new ArrayList<>(summaries.size());
        for (BlockSummary summary : summaries) {
            lines.add(renderLine(summary));
        }
        int total = lines.size();
        String header = "Block 模板摘要（命中 " + total + " 个；来源="
                + (snapshotAvailable ? "快照" : "空集降级") + "）：";
        int best = 0;
        int running = 0;
        for (int k = 1; k <= total; k++) {
            running += lines.get(k - 1).length() + (k == 1 ? 0 : 1);
            boolean truncated = k < total;
            int cost = header.length() + 1 + running + (truncated ? 1 + footer(k, total).length() : 0);
            if (cost <= budgetChars) {
                best = k;
            } else {
                break;
            }
        }
        if (best == 0) {
            String empty = header + "\n" + footer(0, total);
            return ContextText.clip(empty, budgetChars);
        }
        StringBuilder out = new StringBuilder();
        out.append(header);
        for (int i = 0; i < best; i++) {
            out.append('\n').append(lines.get(i));
        }
        if (best < total) {
            out.append('\n').append(footer(best, total));
        }
        return ContextText.clip(out.toString(), budgetChars);
    }

    private static String renderLine(BlockSummary block) {
        String deps = block.dependencies().isEmpty() ? "-" : String.join(",", block.dependencies());
        StringBuilder line = new StringBuilder("- ")
                .append(ContextText.compact(block.name()))
                .append("（id: ").append(ContextText.compact(block.id()))
                .append("；分类: ").append(ContextText.compact(block.category()))
                .append("；依赖: ").append(ContextText.compact(deps))
                .append("）");
        if (!block.whenToUse().isEmpty()) {
            line.append("：").append(ContextText.clip(ContextText.compact(block.whenToUse()), MAX_WHEN_TO_USE_CHARS));
        }
        if (!block.promptHint().isEmpty()) {
            line.append(" 提示：")
                    .append(ContextText.clip(ContextText.compact(block.promptHint()), MAX_PROMPT_HINT_CHARS));
        }
        return line.toString();
    }

    private static String footer(int listed, int total) {
        return "（已裁剪：仅列出 " + listed + "/" + total + " 个 Block；其余可按关键词/分类再次检索）";
    }

    private record Scored(BlockSummary block, int score) {
    }
}

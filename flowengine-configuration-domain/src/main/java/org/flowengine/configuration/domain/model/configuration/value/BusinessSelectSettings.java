package org.flowengine.configuration.domain.model.configuration.value;

import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

/**
 * 业务下拉配置值对象（人员选择器/信息系统/文章详情/专题详情）。
 *
 * <p>十个前端契约键的单一真源：updateInfo「携带才更新」（null 字段不落 KV，
 * 十字段全 null 时整份不写）、findData 把值强转字符串（null 保持 null）。
 * 原先应用层 updateConfig 与 mergeBusiConfig 各写一遍键名与非 null 收集，收进本值对象。
 *
 * <p>toKvMap 保持 HashMap 与原 put 顺序，序列化键序与原实现一致。
 */
@Getter
public final class BusinessSelectSettings {

    private final String defaultSelect;
    private final String indexThematicType;
    private final String indexColumn;
    private final String indexType;
    private final String articleThematicType;
    private final String articleColumn;
    private final String articleType;
    private final String thematicType;
    private final String thematicColumn;
    private final String thematic;

    private BusinessSelectSettings(String defaultSelect, String indexThematicType, String indexColumn,
                                   String indexType, String articleThematicType, String articleColumn,
                                   String articleType, String thematicType, String thematicColumn,
                                   String thematic) {
        this.defaultSelect = defaultSelect;
        this.indexThematicType = indexThematicType;
        this.indexColumn = indexColumn;
        this.indexType = indexType;
        this.articleThematicType = articleThematicType;
        this.articleColumn = articleColumn;
        this.articleType = articleType;
        this.thematicType = thematicType;
        this.thematicColumn = thematicColumn;
        this.thematic = thematic;
    }

    public static BusinessSelectSettings of(String defaultSelect, String indexThematicType, String indexColumn,
                                            String indexType, String articleThematicType, String articleColumn,
                                            String articleType, String thematicType, String thematicColumn,
                                            String thematic) {
        return new BusinessSelectSettings(defaultSelect, indexThematicType, indexColumn, indexType,
                articleThematicType, articleColumn, articleType, thematicType, thematicColumn, thematic);
    }

    /** 仅收集非 null 字段；保持 HashMap 与原 put 顺序，序列化键序与原实现一致 */
    public Map<String, Object> toKvMap() {
        Map<String, Object> map = new HashMap<>();
        if (defaultSelect != null) map.put("defaultSelect", defaultSelect);
        if (indexThematicType != null) map.put("indexThematicType", indexThematicType);
        if (indexColumn != null) map.put("indexColumn", indexColumn);
        if (indexType != null) map.put("indexType", indexType);
        if (articleThematicType != null) map.put("articleThematicType", articleThematicType);
        if (articleColumn != null) map.put("articleColumn", articleColumn);
        if (articleType != null) map.put("articleType", articleType);
        if (thematicType != null) map.put("thematicType", thematicType);
        if (thematicColumn != null) map.put("thematicColumn", thematicColumn);
        if (thematic != null) map.put("thematic", thematic);
        return map;
    }

    /** 从解析后的 KV Map 还原；缺键为 null，数字/布尔强转字符串 */
    public static BusinessSelectSettings fromKvMap(Map<String, Object> map) {
        return of(ConfigKvEntries.resolveString(map.get("defaultSelect")),
                ConfigKvEntries.resolveString(map.get("indexThematicType")),
                ConfigKvEntries.resolveString(map.get("indexColumn")),
                ConfigKvEntries.resolveString(map.get("indexType")),
                ConfigKvEntries.resolveString(map.get("articleThematicType")),
                ConfigKvEntries.resolveString(map.get("articleColumn")),
                ConfigKvEntries.resolveString(map.get("articleType")),
                ConfigKvEntries.resolveString(map.get("thematicType")),
                ConfigKvEntries.resolveString(map.get("thematicColumn")),
                ConfigKvEntries.resolveString(map.get("thematic")));
    }
}
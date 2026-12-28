package org.flowengine.studio.application.ai.vision.sir;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21：视觉结构中间表示 SIR（§4.9 / §6.7 形状）。
 * SIR 是图/URL 复刻的唯一中间输入：感知层（OCR + VLM + 可选元素识别）产出 SIR，
 * 经映射前校验后再进 Catalog 映射与 UI Document v2 编译；不生成任何 HTML/脚本/代码。
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SirDocument {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private String sirVersion = "1.0";
    private Source source = new Source();
    private Page page = new Page();
    private Tokens tokens = new Tokens();
    private List<Section> sections = new ArrayList<>();
    private List<Unmapped> unmapped = new ArrayList<>();
    /** 感知过程元信息（模型/分块/截断/OCR 降级/耗时），不存原图 base64。 */
    private Map<String, Object> perception = new LinkedHashMap<>();

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Source {
        private String type = "IMAGE";
        private String assetId;
        private Viewport viewport = new Viewport();
        private String format;
        private String sha256;
        private Map<String, Object> chunking;

        @Data
        @Accessors(chain = true)
        @JsonInclude(JsonInclude.Include.NON_NULL)
        public static class Viewport {
            private int width;
            private int height;
        }
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Page {
        private String title;
        private String archetype;
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Tokens {
        private List<String> colors = new ArrayList<>();
        /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：页面真实底色（DOM 计算样式，缺省为空由映射回退默认值）。 */
        private String backgroundColor;
        private String fontFamily = "system";
        private List<Integer> fontSizes = new ArrayList<>();
        private Integer radius;
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Layout {
        private String type;
        private String align;
        private String justify;
        private Integer gap;
        private Integer columns;
        private String direction;
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Chart {
        private String type;
        private String title;
        private List<String> series = new ArrayList<>();
        private List<String> categories = new ArrayList<>();
        /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：图表数据来源（echarts-instance/chartjs-instance/image-hint 等）。 */
        private String source;
        /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：页面图表真实数值（首个系列，纯数字；无则不写）。 */
        private List<Double> values;
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Child {
        private String id;
        private String catalogType;
        private String text;
        private Map<String, Object> props = new LinkedHashMap<>();
        private Double confidence;
        /** [x, y, width, height] 像素坐标（相对所属分块左上角；合并后为整图坐标）。 */
        private double[] bbox;
        private Chart chart;
        private String icon;
        private Boolean interactive;
        private Map<String, Object> style;
        /** 文本来源：vlm / ocr / merged / vlm-text-audit */
        private String textSource;
        /** 20261227-chenweihua 嵌套子项（保留区块/容器层级，不再一律展平）。 */
        private List<Child> children;
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Section {
        private String id;
        private String role;
        private Layout layout;
        private double[] bbox;
        private List<Child> children = new ArrayList<>();
        private Double confidence;
        private String chunkId;
    }

    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Unmapped {
        private String elementId;
        private String reason;
        private String suggestion;
    }

    @JsonProperty("sections")
    public List<Section> getSections() {
        return sections;
    }

    public String toJson() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (Exception e) {
            throw new IllegalStateException("SIR 序列化失败", e);
        }
    }

    public int childCount() {
        int total = 0;
        if (sections != null) {
            for (Section section : sections) {
                total += countDescendants(section.getChildren());
            }
        }
        return total;
    }

    public List<Child> allChildren() {
        List<Child> out = new ArrayList<>();
        if (sections != null) {
            for (Section section : sections) {
                collectDescendants(section.getChildren(), out);
            }
        }
        return out;
    }

    /** 20261227-chenweihua：递归统计所有层级的子项数量。 */
    public static int countDescendants(List<Child> children) {
        if (children == null || children.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Child child : children) {
            if (child == null) {
                continue;
            }
            total++;
            total += countDescendants(child.getChildren());
        }
        return total;
    }

    /** 20261227-chenweihua：先序递归收集所有层级子项（含容器与后代）。 */
    public static void collectDescendants(List<Child> children, List<Child> out) {
        if (children == null || out == null) {
            return;
        }
        for (Child child : children) {
            if (child == null) {
                continue;
            }
            out.add(child);
            collectDescendants(child.getChildren(), out);
        }
    }
}

package org.flowengine.filemanager.application.filemanager.service.office.quire;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 20261111-chenweihua：docx 内容控件解析（B 线 T0-10，契约 §4.4.2）。
 *
 * <p><b>数据载体</b>：每个 {@code <w:sdt>} 的 {@code <w:tag w:val="...">} 里是一段 JSON：
 * {@code {"v":1,"sid":"oaq_7f3a2c","id":"fld_a1b2c3","type":"oaText","label":"申请编号",
 * "required":true,"config":{"maxLength":64},"val":"SQ-2026-0001"}}。
 * 中文名以 {@code w:alias/@w:val} 优先（Word 里显示的控件名），为空才回退 tag.label。
 * 值以 {@code tag.val} 为准；{@code val="@content"} 是「超长文本放正文」的哨兵，此时读控件可见文字。</p>
 *
 * <p><b>容错口径</b>（单个控件写坏不能导致整篇文档打不开）：</p>
 * <ul>
 *   <li>没有 w:tag、tag 不是合法 JSON、v!=1、id 不匹配 {@code ^fld_[0-9a-f]{6}$}、
 *       type 不在 13 项枚举内 → 跳过并 warn；</li>
 *   <li>同一 id 多次出现 → 只取首次，后续跳过并 warn；</li>
 *   <li>缺 {@code word/document.xml}、不是 zip、XML 损坏 → 422「文档结构不受支持」，
 *       这是整篇文档不可解析，不属于可容错的控件问题。</li>
 * </ul>
 *
 * <p><b>为什么用 StAX</b>：document.xml 动辄数 MB，DOM 建树只为读几十个控件属于白烧内存；
 * StAX 单遍流式扫，内存只与嵌套 sdt 深度有关。POI 的 XWPF 对 w:sdt 支持不完整，也不是本项目的依赖。</p>
 */
@Slf4j
@Component
public class OaQuireDocxParser {

    /** WordprocessingML 主命名空间；WPS 导出的 docx 前缀可能不同，但命名空间固定 */
    private static final String WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    /** 正文部件 */
    private static final String DOCUMENT_PART = "word/document.xml";
    /** 保护设置部件（可能存在 documentProtection，声明 forms 保护） */
    private static final String SETTINGS_PART = "word/settings.xml";
    /** 单份 XML 解压上限，防 zip 炸弹拖垮堆 */
    private static final int MAX_PART_BYTES = 20 * 1024 * 1024;
    /** 组件 ID 契约：fld_ + 6 位小写十六进制，落库列名为 f_ + 组件 ID */
    private static final Pattern COMPONENT_ID = Pattern.compile("^fld_[0-9a-f]{6}$");
    /** 超长文本哨兵：值放正文，tag.val 只占位 */
    private static final String CONTENT_SENTINEL = "@content";
    /** 中文名缺省值（契约 §4.4.2 第 4 条） */
    private static final String DEFAULT_LABEL = "未命名字段";
    /** 契约 §5.0 冻结的组件类型（17 种）；不在其中的 tag 一律当作非本协议控件 */
    private static final Set<String> SUPPORTED_TYPES = Set.of(
            "oaText", "oaTextarea", "oaSelect", "oaSwitch", "oaDate", "oaImage",
            "oaRadio", "oaCheckboxGroup", "oaTime", "oaDateTime", "oaTimeRange", "oaDateRange", "oaSignature",
            "oaCurrentDate", "oaCurrentDateTime", "oaUserName", "oaDeptName");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 解析文档：组件清单 + 文档保护信息。
     *
     * @param docxBytes docx 原始字节
     * @return 解析结果；没有本协议控件时 components 为空列表（不是错误）
     * @throws ServiceException 422 文档结构不受支持
     */
    public ParsedDocument parse(byte[] docxBytes) {
        if (docxBytes == null || docxBytes.length == 0) {
            throw new ServiceException("文档结构不受支持", 422);
        }
        byte[] documentXml = null;
        byte[] settingsXml = null;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docxBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                // 少数工具（Windows 资源管理器/旧压缩库）会把条目名写成反斜杠，先归一化再比对
                String name = entry.getName().replace('\\', '/');
                if (DOCUMENT_PART.equals(name)) {
                    documentXml = readAll(zip);
                } else if (SETTINGS_PART.equals(name)) {
                    settingsXml = readAll(zip);
                }
                // 两个部件都拿到就提前结束，避免无谓解压图片等大条目
                if (documentXml != null && settingsXml != null) {
                    break;
                }
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[OaQuireParser] 读取 docx 失败: {}", e.getMessage());
            throw new ServiceException("文档结构不受支持", 422);
        }
        if (documentXml == null) {
            throw new ServiceException("文档结构不受支持", 422);
        }

        List<Component> components = parseComponents(documentXml);
        boolean protectedDoc = false;
        String protectKind = null;
        if (settingsXml != null) {
            String[] protection = parseProtection(settingsXml);
            protectKind = protection[0];
            protectedDoc = "1".equals(protection[1]);
        }
        log.debug("[OaQuireParser] 解析完成: components={}, protected={}, kind={}",
                components.size(), protectedDoc, protectKind);
        return new ParsedDocument(components, protectedDoc, protectKind);
    }

    // ==================== document.xml ====================

    /** 扫描正文里的全部 w:sdt，按文档顺序返回合法组件 */
    private List<Component> parseComponents(byte[] xml) {
        List<Component> components = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        Deque<Frame> stack = new ArrayDeque<>();
        XMLStreamReader reader = null;
        try {
            reader = newReader(xml);
            // StAX 没有 getDepth()，必须自己数：START +1 / END -1；
            // getElementText() 会消费对应 END，那里手动 -1 补齐。
            int depth = 0;
            int sequence = 0;
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    depth++;
                    boolean wordNs = WORD_NS.equals(reader.getNamespaceURI());
                    if (wordNs && "sdt".equals(reader.getLocalName())) {
                        stack.push(new Frame(depth, ++sequence));
                        continue;
                    }
                    Frame top = stack.peek();
                    if (top == null || !wordNs) {
                        continue;
                    }
                    switch (reader.getLocalName()) {
                        case "sdtPr" -> {
                            // sdtPr 一定在 sdtContent 之前，两个标记互斥
                            if (top.propsDepth < 0 && top.contentDepth < 0) {
                                top.propsDepth = depth;
                            }
                        }
                        case "sdtContent" -> {
                            top.propsDepth = -1;
                            top.contentDepth = depth;
                        }
                        case "tag" -> {
                            if (top.propsDepth > 0) {
                                top.tag = attribute(reader, "val");
                            }
                        }
                        case "alias" -> {
                            if (top.propsDepth > 0) {
                                top.alias = attribute(reader, "val");
                            }
                        }
                        case "t" -> {
                            // 只累积当前最深控件的可见文字；嵌套控件的文字归内层
                            if (top.contentDepth > 0) {
                                top.text.append(reader.getElementText());
                                depth--;
                            }
                        }
                        case "tab" -> {
                            if (top.contentDepth > 0) {
                                top.text.append(' ');
                            }
                        }
                        default -> {
                            // rPr/pPr/bookmark 等与本协议无关
                        }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    Frame top = stack.peek();
                    boolean wordNs = WORD_NS.equals(reader.getNamespaceURI());
                    String local = reader.getLocalName();
                    if (top != null) {
                        if (wordNs && "sdtPr".equals(local) && top.propsDepth == depth) {
                            top.propsDepth = -1;
                        } else if (wordNs && "sdtContent".equals(local) && top.contentDepth == depth) {
                            top.contentDepth = -1;
                        } else if (wordNs && "p".equals(local) && top.contentDepth > 0) {
                            // 段落结束补换行：多行文本（oaTextarea）读回来才有分行
                            top.text.append('\n');
                        } else if (wordNs && "sdt".equals(local) && top.depth == depth) {
                            stack.pop();
                            Component component = toComponent(top);
                            if (component == null) {
                                // 非本协议控件，继续扫描
                            } else if (!seenIds.add(component.getComponentId())) {
                                log.warn("[OaQuireParser] 组件 ID 重复，保留首次出现的控件: id={}",
                                        component.getComponentId());
                            } else {
                                components.add(component);
                            }
                        }
                    }
                    depth--;
                }
            }
        } catch (Exception e) {
            log.warn("[OaQuireParser] 解析 document.xml 失败: {}", e.getMessage());
            throw new ServiceException("文档结构不受支持", 422);
        } finally {
            closeQuietly(reader);
        }
        // 嵌套时内层先结束，出栈顺序与文档顺序相反，按扫描序号排回来
        components.sort((a, b) -> Integer.compare(a.getOrder(), b.getOrder()));
        return components;
    }

    /**
     * 帧 → 组件；不满足协议返回 null。
     *
     * <p>label 优先级：w:alias → tag.label → 「未命名字段」。
     * value 优先级：tag.val（"@content" 时取正文可见文字）→ 正文可见文字。</p>
     */
    private static Component toComponent(Frame frame) {
        if (frame.tag == null || frame.tag.isBlank()) {
            return null;
        }
        JsonNode tag;
        try {
            tag = MAPPER.readTree(frame.tag);
        } catch (Exception e) {
            log.warn("[OaQuireParser] w:tag 不是合法 JSON，跳过: {}", abbreviate(frame.tag));
            return null;
        }
        if (tag == null || !tag.isObject()) {
            log.warn("[OaQuireParser] w:tag 不是 JSON 对象，跳过: {}", abbreviate(frame.tag));
            return null;
        }
        if (tag.path("v").asInt(0) != 1) {
            return null;
        }
        String componentId = text(tag.get("id"));
        if (componentId == null || !COMPONENT_ID.matcher(componentId).matches()) {
            log.warn("[OaQuireParser] 组件 ID 不合法，跳过: {}", abbreviate(String.valueOf(componentId)));
            return null;
        }
        String type = text(tag.get("type"));
        if (type == null || !SUPPORTED_TYPES.contains(type)) {
            log.warn("[OaQuireParser] 组件类型不在契约枚举内，跳过: id={}, type={}", componentId, type);
            return null;
        }

        String alias = frame.alias == null ? null : frame.alias.trim();
        String tagLabel = text(tag.get("label"));
        String label = alias != null && !alias.isEmpty() ? alias
                : tagLabel != null && !tagLabel.isBlank() ? tagLabel.trim() : DEFAULT_LABEL;

        String visibleText = frame.text.toString().replace("\r", "").trim();
        String value = resolveValue(tag.get("val"), visibleText);

        Component component = new Component();
        component.setComponentId(componentId);
        component.setSid(text(tag.get("sid")));
        component.setLabel(label);
        component.setType(type);
        component.setRequired(tag.path("required").asBoolean(false));
        component.setConfig(toConfig(tag.get("config")));
        component.setValue(value);
        component.setText(visibleText);
        component.setOrder(frame.order);
        return component;
    }

    /** tag.val → 字符串值；对象/数组原样序列化（图片、时间段都是 JSON 字符串） */
    private static String resolveValue(JsonNode val, String visibleText) {
        if (val == null || val.isNull()) {
            return visibleText;
        }
        if (val.isTextual()) {
            String text = val.asText();
            return CONTENT_SENTINEL.equals(text) ? visibleText : text;
        }
        return val.toString();
    }

    /** tag.config → Map（原样透传给前端，不认识的键也保留） */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> toConfig(JsonNode config) {
        if (config == null || !config.isObject()) {
            return new LinkedHashMap<>(0);
        }
        try {
            return MAPPER.convertValue(config, Map.class);
        } catch (Exception e) {
            log.warn("[OaQuireParser] config 转换失败，按空对象处理: {}", e.getMessage());
            return new LinkedHashMap<>(0);
        }
    }

    // ==================== settings.xml（文档保护） ====================

    /**
     * 读 {@code <w:documentProtection w:edit="forms" w:enforcement="1"/>}。
     *
     * @return [protectKind, enforcement]；没有该元素时返回 [null, "0"]
     */
    private String[] parseProtection(byte[] xml) {
        XMLStreamReader reader = null;
        try {
            reader = newReader(xml);
            while (reader.hasNext()) {
                if (reader.next() != XMLStreamConstants.START_ELEMENT) {
                    continue;
                }
                if (!WORD_NS.equals(reader.getNamespaceURI())
                        || !"documentProtection".equals(reader.getLocalName())) {
                    continue;
                }
                String edit = null;
                String enforcement = null;
                for (int i = 0; i < reader.getAttributeCount(); i++) {
                    if (!WORD_NS.equals(reader.getAttributeNamespace(i))) {
                        continue;
                    }
                    String name = reader.getAttributeLocalName(i);
                    if ("edit".equals(name)) {
                        edit = reader.getAttributeValue(i);
                    } else if ("enforcement".equals(name)) {
                        enforcement = reader.getAttributeValue(i);
                    }
                }
                boolean enforced = "1".equals(enforcement) || "true".equalsIgnoreCase(enforcement)
                        || "on".equalsIgnoreCase(enforcement);
                return new String[]{edit, enforced ? "1" : "0"};
            }
        } catch (Exception e) {
            // 保护信息只影响「是否显示解锁按钮」，解析失败按未保护处理，不阻断打开
            log.warn("[OaQuireParser] settings.xml 解析失败，按未保护处理: {}", e.getMessage());
        } finally {
            closeQuietly(reader);
        }
        return new String[]{null, "0"};
    }

    // ==================== 通用工具 ====================

    private static XMLStreamReader newReader(byte[] xml) throws Exception {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        // XXE 防护：docx 正文是外部输入，禁止 DTD / 外部实体
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.IS_COALESCING, true);
        return factory.createXMLStreamReader(new ByteArrayInputStream(xml));
    }

    /** 限长读取 zip 条目 */
    private static byte[] readAll(ZipInputStream zip) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(64 * 1024, MAX_PART_BYTES));
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = zip.read(buffer)) > 0) {
            total += read;
            if (total > MAX_PART_BYTES) {
                throw new ServiceException("文档正文过大，无法解析", 422);
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /** 读无前缀属性值（w:val 在 StAX 里 localName 就是 val） */
    private static String attribute(XMLStreamReader reader, String localName) {
        for (int i = 0; i < reader.getAttributeCount(); i++) {
            if (localName.equals(reader.getAttributeLocalName(i))) {
                return reader.getAttributeValue(i);
            }
        }
        return null;
    }

    private static void closeQuietly(XMLStreamReader reader) {
        if (reader == null) {
            return;
        }
        try {
            reader.close();
        } catch (Exception ignored) {
            // 关闭失败不影响已解析出的结果
        }
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private static String abbreviate(String s) {
        return s.length() <= 120 ? s : s.substring(0, 120) + "...";
    }

    /** 解析过程中的 sdt 帧：深度、扫描序号、属性区/内容区深度、协议属性与可见文字 */
    private static final class Frame {
        private final int depth;
        private final int order;
        private int propsDepth = -1;
        private int contentDepth = -1;
        private String tag;
        private String alias;
        private final StringBuilder text = new StringBuilder();

        private Frame(int depth, int order) {
            this.depth = depth;
            this.order = order;
        }
    }

    /**
     * 解析结果：组件清单 + 文档保护。
     *
     * @param components  按文档顺序排列的组件
     * @param protectedDoc 是否启用了编辑保护
     * @param protectKind  保护类型（forms/readOnly/comments/trackedChanges），未保护为 null
     */
    public record ParsedDocument(List<Component> components, boolean protectedDoc, String protectKind) {
    }

    /** 解析出的组件（字段名与契约 §5.2 一致，避免转换时再映射一遍） */
    @Data
    public static class Component {
        /** 组件 ID：fld_xxxxxx，同时是物理列名 f_<id> 与视图 component_id */
        private String componentId;
        /** 文档内组件批次标识（A1 生成），用于前端定位控件 */
        private String sid;
        /** 中文名：w:alias 优先，回退 tag.label */
        private String label;
        /** 13 种业务类型之一：oaText/oaTextarea/oaSelect/... */
        private String type;
        /** 是否必填 */
        private boolean required;
        /** 组件配置（选项、最大长度等），原样透传 */
        private Map<String, Object> config;
        /** 当前值：tag.val；"@content" 时取正文可见文字；图片/区间为 JSON 字符串 */
        private String value;
        /** 控件在正文里的可见文字（显示用，和 value 可能不同，例如下拉显示 text 存 value） */
        private String text;
        /** 文档内出现序号，用于还原嵌套控件的正确顺序 */
        private int order;
    }
}

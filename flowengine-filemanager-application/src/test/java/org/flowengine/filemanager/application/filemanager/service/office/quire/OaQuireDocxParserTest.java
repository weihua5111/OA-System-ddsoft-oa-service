package org.flowengine.filemanager.application.filemanager.service.office.quire;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * docx 组件解析器单测（B 线 T0-10 验收）。
 *
 * <p>夹具在内存里现拼 zip，不往仓库塞二进制 docx：
 * 测试意图（tag 协议、容错、嵌套顺序、保护信息）全部可读，评审时不用解压附件。</p>
 */
@Tag("local")
class OaQuireDocxParserTest {

    private final OaQuireDocxParser parser = new OaQuireDocxParser();

    @Test
    void 解析契约样例_顺序与取值正确() {
        OaQuireDocxParser.ParsedDocument doc = parser.parse(docx(CONTRACT_DOCUMENT_XML, CONTRACT_SETTINGS_XML));
        List<OaQuireDocxParser.Component> components = doc.components();

        assertThat(components).hasSize(6);
        assertThat(components).extracting(OaQuireDocxParser.Component::getComponentId)
                .containsExactly("fld_a1b2c3", "fld_d4e5f6", "fld_123abc", "fld_654321", "fld_aaaaaa", "fld_bbbbbb");

        OaQuireDocxParser.Component text = components.get(0);
        assertThat(text.getLabel()).as("w:alias 优先于 tag.label").isEqualTo("姓名");
        assertThat(text.getType()).isEqualTo("oaText");
        assertThat(text.isRequired()).isTrue();
        assertThat(text.getValue()).isEqualTo("张三");
        assertThat(text.getSid()).isEqualTo("s1");
        assertThat(text.getConfig()).containsEntry("maxLength", 10);

        OaQuireDocxParser.Component textarea = components.get(1);
        assertThat(textarea.getValue()).as("@content 取正文可见文字").isEqualTo("第一行\n第二行");

        assertThat(components.get(2).getValue()).isEqualTo("1");
        assertThat(components.get(3).getValue()).as("对象值序列化为 JSON 字符串").isEqualTo("{\"url\":\"/a.png\"}");
        assertThat(components.get(4).getLabel()).isEqualTo("外层");
        assertThat(components.get(5).getLabel()).isEqualTo("内层");

        assertThat(doc.protectedDoc()).isTrue();
        assertThat(doc.protectKind()).isEqualTo("forms");
    }

    @Test
    void 无内容控件返回空列表() {
        OaQuireDocxParser.ParsedDocument doc = parser.parse(docx(
                "<w:document xmlns:w=\"" + OaQuireDocxParserTest.W_NS + "\"><w:body><w:p/></w:body></w:document>", null));
        assertThat(doc.components()).isEmpty();
        assertThat(doc.protectedDoc()).isFalse();
    }

    @Test
    void 缺正文部件抛422() {
        assertThatThrownBy(() -> parser.parse(zip("word/styles.xml", "<x/>")))
                .isInstanceOf(ServiceException.class)
                .satisfies(e -> assertThat(((ServiceException) e).getCode()).isEqualTo(422));
    }

    @Test
    void 损坏文件抛422() {
        assertThatThrownBy(() -> parser.parse(new byte[]{1, 2, 3, 4}))
                .isInstanceOf(ServiceException.class)
                .satisfies(e -> assertThat(((ServiceException) e).getCode()).isEqualTo(422));
    }

    // ==================== 夹具 ====================

    static final String W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    /** 6 个合法组件 + 5 类应被跳过的坏控件 */
    private static final String CONTRACT_DOCUMENT_XML = """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:sdt>
                  <w:sdtPr>
                    <w:alias w:val="姓名"/>
                    <w:tag w:val="{&quot;v&quot;:1,&quot;sid&quot;:&quot;s1&quot;,&quot;id&quot;:&quot;fld_a1b2c3&quot;,&quot;type&quot;:&quot;oaText&quot;,&quot;label&quot;:&quot;Name&quot;,&quot;required&quot;:true,&quot;config&quot;:{&quot;maxLength&quot;:10},&quot;val&quot;:&quot;张三&quot;}"/>
                  </w:sdtPr>
                  <w:sdtContent><w:r><w:t>张三</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr><w:tag w:val="{&quot;v&quot;:1,&quot;sid&quot;:&quot;s2&quot;,&quot;id&quot;:&quot;fld_d4e5f6&quot;,&quot;type&quot;:&quot;oaTextarea&quot;,&quot;label&quot;:&quot;请假事由&quot;,&quot;val&quot;:&quot;@content&quot;}"/></w:sdtPr>
                  <w:sdtContent>
                    <w:p><w:r><w:t>第一行</w:t></w:r></w:p>
                    <w:p><w:r><w:t>第二行</w:t></w:r></w:p>
                  </w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr>
                    <w:alias w:val="是否加急"/>
                    <w:tag w:val="{&quot;v&quot;:1,&quot;sid&quot;:&quot;s3&quot;,&quot;id&quot;:&quot;fld_123abc&quot;,&quot;type&quot;:&quot;oaSwitch&quot;,&quot;val&quot;:&quot;1&quot;}"/>
                  </w:sdtPr>
                  <w:sdtContent><w:r><w:t>是</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr>
                    <w:alias w:val="截图"/>
                    <w:tag w:val="{&quot;v&quot;:1,&quot;sid&quot;:&quot;s4&quot;,&quot;id&quot;:&quot;fld_654321&quot;,&quot;type&quot;:&quot;oaImage&quot;,&quot;val&quot;:{&quot;url&quot;:&quot;/a.png&quot;}}"/>
                  </w:sdtPr>
                  <w:sdtContent><w:r><w:t>[图片]</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr>
                    <w:alias w:val="外层"/>
                    <w:tag w:val="{&quot;v&quot;:1,&quot;sid&quot;:&quot;s5&quot;,&quot;id&quot;:&quot;fld_aaaaaa&quot;,&quot;type&quot;:&quot;oaText&quot;,&quot;val&quot;:&quot;OUT&quot;}"/>
                  </w:sdtPr>
                  <w:sdtContent><w:p>
                    <w:r><w:t>外</w:t></w:r>
                    <w:sdt>
                      <w:sdtPr>
                        <w:alias w:val="内层"/>
                        <w:tag w:val="{&quot;v&quot;:1,&quot;sid&quot;:&quot;s6&quot;,&quot;id&quot;:&quot;fld_bbbbbb&quot;,&quot;type&quot;:&quot;oaSelect&quot;,&quot;val&quot;:&quot;a&quot;}"/>
                      </w:sdtPr>
                      <w:sdtContent><w:r><w:t>A</w:t></w:r></w:sdtContent>
                    </w:sdt>
                  </w:p></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt><w:sdtPr><w:alias w:val="目录控件"/></w:sdtPr><w:sdtContent><w:r><w:t>目录</w:t></w:r></w:sdtContent></w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr><w:tag w:val="{&quot;v&quot;:1,&quot;id&quot;:&quot;fld_ZZZZZZ&quot;,&quot;type&quot;:&quot;oaText&quot;}"/></w:sdtPr>
                  <w:sdtContent><w:r><w:t>坏 ID</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr><w:tag w:val="{&quot;v&quot;:1,&quot;id&quot;:&quot;fld_cccccc&quot;,&quot;type&quot;:&quot;oaUnknown&quot;}"/></w:sdtPr>
                  <w:sdtContent><w:r><w:t>未知类型</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr><w:tag w:val="{&quot;v&quot;:2,&quot;id&quot;:&quot;fld_dddddd&quot;,&quot;type&quot;:&quot;oaText&quot;}"/></w:sdtPr>
                  <w:sdtContent><w:r><w:t>版本不符</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
                <w:p><w:sdt>
                  <w:sdtPr><w:tag w:val="{&quot;v&quot;:1,&quot;id&quot;:&quot;fld_a1b2c3&quot;,&quot;type&quot;:&quot;oaText&quot;,&quot;val&quot;:&quot;重复&quot;}"/></w:sdtPr>
                  <w:sdtContent><w:r><w:t>重复</w:t></w:r></w:sdtContent>
                </w:sdt></w:p>
              </w:body>
            </w:document>
            """;

    private static final String CONTRACT_SETTINGS_XML = """
            <w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:documentProtection w:edit="forms" w:enforcement="1"/>
            </w:settings>
            """;

    private static byte[] docx(String documentXml, String settingsXml) {
        if (settingsXml == null) {
            return zip(OaQuireDocxParserTest.DOCUMENT_PART, documentXml);
        }
        return zip(OaQuireDocxParserTest.DOCUMENT_PART, documentXml,
                OaQuireDocxParserTest.SETTINGS_PART, settingsXml);
    }

    /** 按 key/value 序列拼 zip，条目名用正斜杠（docx 规范） */
    private static byte[] zip(String... namesAndContents) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (int i = 0; i < namesAndContents.length; i += 2) {
                zip.putNextEntry(new ZipEntry(namesAndContents[i]));
                zip.write(namesAndContents[i + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    /** 与解析器内部常量保持一致；集中声明避免测试里散落魔法字符串 */
    private static final String DOCUMENT_PART = "word/document.xml";
    private static final String SETTINGS_PART = "word/settings.xml";
}

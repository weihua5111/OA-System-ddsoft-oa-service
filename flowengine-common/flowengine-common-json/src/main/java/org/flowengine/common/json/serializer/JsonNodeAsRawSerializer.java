package org.flowengine.common.json.serializer;

import com.fasterxml.jackson.databind.JsonNode;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Jackson 2 {@code JsonNode} 的 Jackson 3 原生 JSON 序列化器。
 *
 * <p><b>要解决的问题（20261102 实测确认）</b><br>
 * Spring Boot 4.x 起 HTTP 响应由 Jackson 3（{@code tools.jackson}）序列化，而本项目大量 VO
 * （如 {@code StepSettingVO} 的 {@code formConfig / buttonConfig / userConfig / efficiencyConfig}
 * 等 20+ 个 JSON 列字段）仍声明为 Jackson 2 的 {@code com.fasterxml.jackson.databind.JsonNode}
 * —— Service 层用 Jackson 2 的 {@code ObjectMapper.readTree()} 解析数据库 JSON 列后直接塞进 VO。
 *
 * <p>Jackson 3 完全不认识 Jackson 2 的树模型类型，于是把 {@code JsonNode} 当成普通 JavaBean，
 * 用 getter 反射输出成一堆内省标志位：
 * <pre>{"array":false,"bigDecimal":false,"containerNode":false,"empty":true,
 *  "nodeType":"NULL","null":true,"object":false,...}</pre>
 * 实测接口 {@code POST /workflow/step/setting/batch-get} 的全部 JSON 列均为此形态，
 * 真实配置内容一个字节都没有返回给前端。
 *
 * <p><b>次生危害（比读不到更严重）</b><br>
 * 前端 {@code ProcessDefSet.vue#asJson()} 对"对象"只做 {@code JSON.parse(JSON.stringify(v))}，
 * 原样收下这坨垃圾并写入按步骤缓存；下次保存时又被 {@code JSON.stringify} 回传，
 * 后端 {@code form_config / user_config} 等列被覆盖成垃圾（已在 dev 库 version=8 的 7 行实测复现）。
 * 即"读取一次错，保存一次就把库也写坏"的自毁循环。
 *
 * <p><b>修复方式</b><br>
 * 与 {@link NumberAsStringSerializer} 同一套路：不改业务代码、不改 VO 类型，
 * 由 {@link org.flowengine.common.json.config.JacksonConfig} 在全局 Jackson 3 模块上注册本序列化器，
 * 把 Jackson 2 的 {@code JsonNode} 按其原始 JSON 文本输出。
 *
 * <p><b>输出规则</b>
 * <ul>
 *   <li>{@code null} / {@code NullNode} / {@code MissingNode} → JSON {@code null}。
 *       前端 {@code if (s.formConfig)} 因此判假，不再写入缓存，保存时发 {@code undefined}，
 *       由后端 mapper 的 {@code COALESCE} 保留库中原值——回到"未配置"的正确语义。</li>
 *   <li>其余节点 → {@code writeRawValue(node.toString())}，即 {@code ObjectNode}/{@code ArrayNode}/
 *       标量节点原样还原为对象/数组/数字/布尔，与升级前 Jackson 2 的响应结构完全一致。</li>
 * </ul>
 *
 * <p>注意：{@code JsonNode.toString()} 恒为合法紧凑 JSON，直接裸写不存在转义遗漏；
 * 数值节点保持原始字面量，不受本模块 Number→String 全局规则影响（那是给 ID 精度用的，
 * JSON 列内部不应被改写类型）。
 *
 * @author 陈伟华
 */
public class JsonNodeAsRawSerializer extends ValueSerializer<JsonNode> {

    /**
     * 声明处理类型。
     * <p>Jackson 3 要求显式声明；注册方（{@code JacksonConfig}）另外按具体子类型逐个登记，
     * 避免依赖序列化器对父类接点的层级回溯匹配。
     */
    @Override
    public Class<?> handledType() {
        return JsonNode.class;
    }

    @Override
    public void serialize(JsonNode value, JsonGenerator gen, SerializationContext provider) throws JacksonException {
        // 空节点统一写 JSON null：前端据此判定"该 Tab 未配置"，不会把垃圾对象当配置缓存
        if (value == null || value.isNull() || value.isMissingNode()) {
            gen.writeNull();
            return;
        }
        // 非裸文本节点必须经 writeRawValue 还原，否则会被再次转成 JavaBean 内省结构
        gen.writeRawValue(value.toString());
    }
}

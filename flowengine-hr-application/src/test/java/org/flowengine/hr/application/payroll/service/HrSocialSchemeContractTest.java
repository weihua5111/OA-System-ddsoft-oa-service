package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.payroll.cmd.HrSocialSchemeCmd;
import org.flowengine.hr.application.payroll.service.impl.HrSocialSchemeApplicationServiceImpl;
import org.flowengine.hr.application.payroll.vo.HrSocialSchemeVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua B4-T4：socialScheme 结构性契约往返钉死（照 HrDtoContractAliasTest 口径，
 * JacksonConfig jackson3JavaTimeCustomizer 同一构建，非裸 mapper）。冻结 DTO HrSocialScheme
 * （types/api/hr/payroll.ts L39-51）嵌套形状：pension/medical/unemployment/housingFund{unit,personal}、
 * injury/maternity{unit}、baseMin/baseMax；实体拍平 10 比率列（B2-T1 裁决）。
 * 钉住：①嵌套出参键集全等 DTO（拍平键不泄漏、数值 JSON number、id 字符串）；
 * ②嵌套入参→服务分解→实体拍平列落值（setScale4/round2 精度口径）；③拍平入参（双形状兼容）同落值；
 * ④实体→VO→Cmd→实体往返闭合；⑤嵌套部分覆盖 null=不改（先读后改口径不变）；⑥双形状同报文嵌套优先。
 * 删 VO 任一嵌套字段 / 服务分解 / HrNumberSerializer 标注本用例必红。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSocialSchemeContractTest {

    private static final Long SCHEME = 91L;

    private static JsonMapper mapper;

    @Mock
    private HrSocialSchemeRepository socialSchemeRepository;
    @Mock
    private HrSocialEnrollmentRepository socialEnrollmentRepository;

    @InjectMocks
    private HrSocialSchemeApplicationServiceImpl service;

    @BeforeAll
    static void buildApplicationMapper() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        mapper = builder.build();
    }

    /** DTO 嵌套形状报文（social-scheme.vue toScheme L145-159 实际提交形状，seed SS1 演示值） */
    private static final String NESTED_JSON = """
            {"city":"北京","year":2026,
             "pension":{"unit":0.16,"personal":0.08},
             "medical":{"unit":0.098,"personal":0.02},
             "unemployment":{"unit":0.005,"personal":0.005},
             "injury":{"unit":0.004},
             "maternity":{"unit":0},
             "housingFund":{"unit":0.12,"personal":0.12},
             "baseMin":6821,"baseMax":35283}
            """;

    /** 拍平形状报文（表单模型键 RATE_FIELDS L61-70 直发兼容），值与 NESTED_JSON 全等 */
    private static final String FLAT_JSON = """
            {"city":"北京","year":2026,
             "pensionUnit":0.16,"pensionPersonal":0.08,
             "medicalUnit":0.098,"medicalPersonal":0.02,
             "unemploymentUnit":0.005,"unemploymentPersonal":0.005,
             "injuryUnit":0.004,"maternityUnit":0,
             "housingFundUnit":0.12,"housingFundPersonal":0.12,
             "baseMin":6821,"baseMax":35283}
            """;

    /** 落库后的实体（比率 scale4、基数 scale2，create/update 共用真源） */
    private HrSocialScheme persisted() {
        return new HrSocialScheme().setId(SCHEME).setCity("北京").setYear(2026)
                .setPensionUnit(new BigDecimal("0.1600")).setPensionPersonal(new BigDecimal("0.0800"))
                .setMedicalUnit(new BigDecimal("0.0980")).setMedicalPersonal(new BigDecimal("0.0200"))
                .setUnemploymentUnit(new BigDecimal("0.0050")).setUnemploymentPersonal(new BigDecimal("0.0050"))
                .setInjuryUnit(new BigDecimal("0.0040")).setMaternityUnit(new BigDecimal("0.0000"))
                .setHousingFundUnit(new BigDecimal("0.1200")).setHousingFundPersonal(new BigDecimal("0.1200"))
                .setBaseMin(new BigDecimal("6821.00")).setBaseMax(new BigDecimal("35283.00"))
                .setRevision(1);
    }

    private void stubCreate() {
        lenient().when(socialSchemeRepository.selectPage(eq(1), eq(500), any(HrSocialScheme.class)))
                .thenReturn(PageResult.of(List.of(), 0L, 1, 500));
        lenient().when(socialSchemeRepository.insert(any())).thenReturn(SCHEME);
    }

    private HrSocialScheme createAndCapture(String json) {
        stubCreate();
        service.create(mapper.readValue(json, HrSocialSchemeCmd.class));
        ArgumentCaptor<HrSocialScheme> ec = ArgumentCaptor.forClass(HrSocialScheme.class);
        verify(socialSchemeRepository).insert(ec.capture());
        return ec.getValue();
    }

    /** 10 拍平比率列 + 基数逐列断言（scale4/scale2 落库精度，两形状/往返共用） */
    private void assertFlatColumns(HrSocialScheme e) {
        assertEquals(new BigDecimal("0.1600"), e.getPensionUnit(), "养老单位 setScale(4)");
        assertEquals(new BigDecimal("0.0800"), e.getPensionPersonal());
        assertEquals(new BigDecimal("0.0980"), e.getMedicalUnit());
        assertEquals(new BigDecimal("0.0200"), e.getMedicalPersonal());
        assertEquals(new BigDecimal("0.0050"), e.getUnemploymentUnit());
        assertEquals(new BigDecimal("0.0050"), e.getUnemploymentPersonal());
        assertEquals(new BigDecimal("0.0040"), e.getInjuryUnit());
        assertEquals(new BigDecimal("0.0000"), e.getMaternityUnit());
        assertEquals(new BigDecimal("0.1200"), e.getHousingFundUnit());
        assertEquals(new BigDecimal("0.1200"), e.getHousingFundPersonal());
        assertEquals(new BigDecimal("6821.00"), e.getBaseMin(), "基数 round2");
        assertEquals(new BigDecimal("35283.00"), e.getBaseMax());
        assertEquals("北京", e.getCity());
        assertEquals(2026, e.getYear());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 出参_嵌套键集全等DTO_拍平键不泄漏_数值Number口径() {
        JsonNode n = mapper.readTree(mapper.writeValueAsString(HrSocialSchemeVo.from(persisted())));
        Map<String, Object> map = mapper.convertValue(HrSocialSchemeVo.from(persisted()), Map.class);
        assertEquals(Set.of("id", "city", "year", "pension", "medical", "unemployment",
                        "injury", "maternity", "housingFund", "baseMin", "baseMax"),
                map.keySet(), "顶层键集全等冻结 DTO（不扩 revision/remark，拍平键不泄漏）");
        for (String pair : List.of("pension", "medical", "unemployment", "housingFund")) {
            assertEquals(Set.of("unit", "personal"), ((Map<String, Object>) map.get(pair)).keySet(),
                    pair + " 嵌套键集 {unit, personal}");
            assertTrue(n.get(pair).get("unit").isNumber(), pair + ".unit 须 JSON number（DTO number，前端嵌套归一失配须出参侧闭合）");
            assertTrue(n.get(pair).get("personal").isNumber(), pair + ".personal 须 JSON number");
        }
        for (String unitOnly : List.of("injury", "maternity")) {
            assertEquals(Set.of("unit"), ((Map<String, Object>) map.get(unitOnly)).keySet(),
                    unitOnly + " 仅 {unit}（个人不缴）");
            assertTrue(n.get(unitOnly).get("unit").isNumber());
        }
        assertEquals(0, new BigDecimal("0.16").compareTo(n.get("pension").get("unit").decimalValue()));
        assertEquals(0, new BigDecimal("0.12").compareTo(n.get("housingFund").get("personal").decimalValue()));
        assertTrue(n.get("id").isTextual(), "id 字符串出参（DTO id:string，雪花防精度丢失）");
        assertEquals("91", n.get("id").asText());
        assertTrue(n.get("year").isNumber(), "year DTO number");
        assertEquals(2026, n.get("year").intValue());
        assertTrue(n.get("baseMin").isNumber(), "baseMin DTO number");
        assertTrue(n.get("baseMax").isNumber(), "baseMax DTO number");
        assertEquals(0, new BigDecimal("6821").compareTo(n.get("baseMin").decimalValue()));
        assertFalse(n.has("pensionUnit"), "拍平内部列名不得泄漏");
        assertFalse(n.has("revision"), "DTO 无 revision 键，契约不扩字段");
        assertFalse(n.has("remark"), "DTO 无 remark 键，契约不扩字段");
    }

    @Test
    void 嵌套入参_create_服务分解_实体拍平列落值() {
        assertFlatColumns(createAndCapture(NESTED_JSON));
    }

    @Test
    void 拍平入参_create_双形状兼容_同落值() {
        assertFlatColumns(createAndCapture(FLAT_JSON));
    }

    @Test
    void 往返闭合_实体到VO出参_回读Cmd_create落原值() {
        HrSocialScheme origin = persisted();
        String voJson = mapper.writeValueAsString(HrSocialSchemeVo.from(origin));
        // 出参 JSON 即入参报文（id 字符串键 Cmd.id Long 承接，create 不落 id 由仓储生成）
        HrSocialScheme back = createAndCapture(voJson);
        assertFlatColumns(back);
        assertEquals(origin.getCity(), back.getCity());
        assertEquals(origin.getYear(), back.getYear());
    }

    @Test
    void update_嵌套部分覆盖_null分量不改_先读后改口径不变() {
        when(socialSchemeRepository.selectById(SCHEME)).thenReturn(persisted());
        lenient().when(socialSchemeRepository.selectPage(eq(1), eq(500), any(HrSocialScheme.class)))
                .thenReturn(PageResult.of(List.of(), 0L, 1, 500));
        when(socialSchemeRepository.updateById(any())).thenReturn(1);

        service.update(mapper.readValue(
                "{\"id\":\"91\",\"revision\":1,\"pension\":{\"unit\":0.17}}", HrSocialSchemeCmd.class));

        ArgumentCaptor<HrSocialScheme> ec = ArgumentCaptor.forClass(HrSocialScheme.class);
        verify(socialSchemeRepository).updateById(ec.capture());
        assertEquals(new BigDecimal("0.1700"), ec.getValue().getPensionUnit(), "嵌套携带分量覆盖");
        assertEquals(new BigDecimal("0.0800"), ec.getValue().getPensionPersonal(), "嵌套缺省分量 null=不改");
        assertEquals(new BigDecimal("0.0980"), ec.getValue().getMedicalUnit(), "未携带对象整体不改");
        assertEquals(new BigDecimal("6821.00"), ec.getValue().getBaseMin());
    }

    @Test
    void 双形状同报文_嵌套优先_拍平兜底() {
        HrSocialScheme e = createAndCapture("""
                {"city":"北京","year":2026,
                 "pension":{"unit":0.17,"personal":0.09},"pensionUnit":0.5,"pensionPersonal":0.5,
                 "medical":{"unit":0.098},"medicalPersonal":0.02,
                 "unemploymentUnit":0.005,"unemploymentPersonal":0.005,
                 "injuryUnit":0.004,"maternityUnit":0,
                 "housingFundUnit":0.12,"housingFundPersonal":0.12,
                 "baseMin":6821,"baseMax":35283}
                """);
        assertEquals(new BigDecimal("0.1700"), e.getPensionUnit(), "嵌套分量优先于拍平键");
        assertEquals(new BigDecimal("0.0900"), e.getPensionPersonal());
        assertEquals(new BigDecimal("0.0200"), e.getMedicalPersonal(), "嵌套缺省分量回落拍平键");
    }

    @Test
    void 嵌套入参_越界与缺数_同一校验门点名拒绝() {
        stubCreate();
        HrSocialSchemeCmd over = mapper.readValue(NESTED_JSON, HrSocialSchemeCmd.class);
        over.getPension().setPersonal(new BigDecimal("1.5"));
        assertEquals("比例「养老个人」须为 0-1 之间的有效数字",
                assertThrows(ServiceException.class, () -> service.create(over)).getMessage());

        HrSocialSchemeCmd missing = mapper.readValue(NESTED_JSON, HrSocialSchemeCmd.class);
        missing.getHousingFund().setPersonal(null);
        assertEquals("比例「公积金个人」须为 0-1 之间的有效数字",
                assertThrows(ServiceException.class, () -> service.create(missing)).getMessage(),
                "嵌套缺数不得静默落 0（create 态 null 由区间门拒）");
    }
}
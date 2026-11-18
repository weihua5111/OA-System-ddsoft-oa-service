package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.core.cmd.HrTalentCmd;
import org.flowengine.hr.application.core.service.impl.HrTalentApplicationServiceImpl;
import org.flowengine.hr.application.core.vo.HrTalentVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.hr.domain.core.repository.HrTalentFollowRepository;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua B4-T4：人才 follows 聚合装配钉死（core.ts L185-194 HrTalent.follows，talent.vue L41 跟进数消费）。
 * list 按 talentId 集合一次查分组防 N+1（多 talent 分组正确）；detail 单查装配；空 follows 恒出空数组不出 null；
 * 出参 JSON follows[] 含冻结契约键 time/text/by（应用 ObjectMapper 口径，照 HrDtoContractAliasTest）。
 * 附：talent update cmd 无 revision 回退先读值成功 / updateById 返 0 仍抛冲突（照四域同构口径）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrTalentFollowAssemblyTest {

    private static final Long T1 = 901L;
    private static final Long T2 = 902L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrTalentRepository talentRepository;
    @Mock
    private HrTalentFollowRepository talentFollowRepository;

    @InjectMocks
    private HrTalentApplicationServiceImpl service;

    private HrTalent talent(Long id, String name) {
        HrTalent t = new HrTalent();
        t.setId(id);
        t.setName(name);
        t.setSource("candidate");
        t.setRevision(2);
        return t;
    }

    private HrTalentFollow follow(Long talentId, String text, String by) {
        HrTalentFollow f = new HrTalentFollow();
        f.setTalentId(talentId);
        f.setFollowTime(LocalDateTime.of(2026, 11, 17, 10, 0, 0));
        f.setContent(text);
        f.setFollowBy(by);
        return f;
    }

    @Test
    void list_多talent分组装配_批量一次查防N加1() {
        when(talentRepository.selectPage(anyInt(), anyInt(), any(HrTalent.class)))
                .thenReturn(PageResult.of(List.of(talent(T1, "甲"), talent(T2, "乙")), 2L, 1, 10));
        when(talentFollowRepository.selectByTalentIds(List.of(T1, T2)))
                .thenReturn(List.of(follow(T1, "电话沟通", "HR"), follow(T1, "面谈", "HR"), follow(T2, "初筛", "HR")));

        PageResult<HrTalentVo> result = service.page(1, 10, null);

        assertEquals(2, result.getRows().size());
        assertEquals(2, result.getRows().get(0).getFollows().size(), "T1 两条跟进归 T1");
        assertEquals("电话沟通", result.getRows().get(0).getFollows().get(0).getContent());
        assertEquals(1, result.getRows().get(1).getFollows().size(), "T2 一条跟进归 T2");
        assertEquals("初筛", result.getRows().get(1).getFollows().get(0).getContent());
        verify(talentFollowRepository, times(1)).selectByTalentIds(List.of(T1, T2));
    }

    @Test
    void list_空follows_出空数组不出null() {
        when(talentRepository.selectPage(anyInt(), anyInt(), any(HrTalent.class)))
                .thenReturn(PageResult.of(List.of(talent(T1, "甲")), 1L, 1, 10));
        when(talentFollowRepository.selectByTalentIds(List.of(T1))).thenReturn(List.of());

        List<HrTalentFollow> follows = service.page(1, 10, null).getRows().get(0).getFollows();

        assertNotNull(follows, "talent.vue r.follows.length 消费——null 即页面坏");
        assertTrue(follows.isEmpty());
    }

    @Test
    void detail_follows单查装配() {
        when(talentRepository.selectById(T1)).thenReturn(talent(T1, "甲"));
        when(talentFollowRepository.selectByTalentIds(List.of(T1)))
                .thenReturn(List.of(follow(T1, "电话沟通", "HR")));

        HrTalentVo vo = service.detail(T1);

        assertEquals(T1, vo.getId());
        assertEquals(1, vo.getFollows().size());
        assertEquals("电话沟通", vo.getFollows().get(0).getContent());
        assertEquals("HR", vo.getFollows().get(0).getFollowBy());
    }

    @Test
    void detail_空follows_出空数组() {
        when(talentRepository.selectById(T1)).thenReturn(talent(T1, "甲"));
        when(talentFollowRepository.selectByTalentIds(List.of(T1))).thenReturn(List.of());

        HrTalentVo vo = service.detail(T1);

        assertNotNull(vo.getFollows());
        assertTrue(vo.getFollows().isEmpty());
    }

    @Test
    void 出参JSON_follows含契约键time_text_by_不泄漏内部列名() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        JsonMapper mapper = builder.build();
        HrTalentVo vo = HrTalentVo.from(talent(T1, "甲"), List.of(follow(T1, "电话沟通", "HR")));

        JsonNode n = mapper.readTree(mapper.writeValueAsString(vo));

        assertTrue(n.has("follows"), "core.ts HrTalent.follows 必须出参");
        JsonNode f = n.get("follows").get(0);
        assertTrue(f.has("time"), "follows[].time 契约键");
        assertTrue(f.has("text"), "follows[].text 契约键");
        assertTrue(f.has("by"), "follows[].by 契约键");
        assertFalse(f.has("followTime"), "内部列名不得泄漏");
        assertFalse(f.has("content"), "内部列名不得泄漏");
        assertFalse(f.has("followBy"), "内部列名不得泄漏");
        assertEquals("2026-11-17 10:00:00", f.get("time").asText());
    }

    @Test
    void update_cmd无revision_回退先读值更新成功() {
        when(talentRepository.selectById(T1)).thenReturn(talent(T1, "甲"));
        when(talentRepository.updateById(any())).thenReturn(1);
        HrTalentCmd cmd = new HrTalentCmd();
        cmd.setId(T1);
        cmd.setName("甲改");

        service.update(cmd);

        ArgumentCaptor<HrTalent> tc = ArgumentCaptor.forClass(HrTalent.class);
        verify(talentRepository).updateById(tc.capture());
        assertEquals(2, tc.getValue().getRevision(), "cmd 无 revision 用先读值作乐观锁基数");
        assertEquals("甲改", tc.getValue().getName());
    }

    @Test
    void update_写回0行_冲突文案仍抛_回退不削弱并发语义() {
        when(talentRepository.selectById(T1)).thenReturn(talent(T1, "甲"));
        when(talentRepository.updateById(any())).thenReturn(0);
        HrTalentCmd cmd = new HrTalentCmd();
        cmd.setId(T1);
        cmd.setName("甲改");

        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }
}
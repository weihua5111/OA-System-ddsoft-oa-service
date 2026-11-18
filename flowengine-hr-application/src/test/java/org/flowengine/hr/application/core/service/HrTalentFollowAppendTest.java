package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrTalentFollowCmd;
import org.flowengine.hr.application.core.service.impl.HrTalentApplicationServiceImpl;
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
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua B4-T4 Important-1：人才跟进追加专用端点服务钉死（talent.vue addFollow 后台态接线真源）。
 * 通用 update 的 HrTalentCmd 无 follows 字段会静默丢数据——追加必须 INSERT hr_talent_follow；
 * time/by 服务端赋值（followTime=now / followBy=登录昵称，审计防伪造，客户端不携带）；
 * talent 不存在拒（del_flag 过滤在仓储 selectById 口径）；text 空白拒；均零写入。
 * 照 HrTrainingEnrollmentCancelTest 的 LoginHelper mockStatic 口径 + HrTalentFollowAssemblyTest 装配口径。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class HrTalentFollowAppendTest {

    private static final Long T1 = 901L;
    private static final String NOT_FOUND = "人才不存在或已删除";
    private static final String TEXT_REQUIRED = "请填写跟进内容";

    @Mock
    private HrTalentRepository talentRepository;
    @Mock
    private HrTalentFollowRepository talentFollowRepository;

    @InjectMocks
    private HrTalentApplicationServiceImpl service;

    private HrTalent talent() {
        HrTalent t = new HrTalent();
        t.setId(T1);
        t.setName("甲");
        t.setSource("candidate");
        t.setRevision(2);
        return t;
    }

    private HrTalentFollowCmd cmd(String text) {
        HrTalentFollowCmd c = new HrTalentFollowCmd();
        c.setText(text);
        return c;
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn("7");
        login.when(LoginHelper::getNickName).thenReturn("张三");
        return login;
    }

    @Test
    void append_成功_insert参数钉死_talentId_content_服务端time_by() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(talentRepository.selectById(T1)).thenReturn(talent());
            LocalDateTime before = LocalDateTime.now();

            service.addFollow(T1, cmd("  电话沟通，意向强烈  "));

            LocalDateTime after = LocalDateTime.now();
            ArgumentCaptor<HrTalentFollow> fc = ArgumentCaptor.forClass(HrTalentFollow.class);
            verify(talentFollowRepository).insert(fc.capture());
            HrTalentFollow f = fc.getValue();
            assertEquals(T1, f.getTalentId(), "跟进必须落在路径 id 的人才上");
            assertEquals("电话沟通，意向强烈", f.getContent(), "text trim 后落 content 列");
            assertEquals("张三", f.getFollowBy(), "by=登录昵称服务端赋值（审计防伪造，不取客户端）");
            assertNotNull(f.getFollowTime(), "time=服务端 now，不取客户端");
            assertFalse(f.getFollowTime().isBefore(before), "followTime 取服务端当前时钟");
            assertFalse(f.getFollowTime().isAfter(after), "followTime 取服务端当前时钟");
            assertEquals("7", f.getCreateBy(), "审计列存登录用户 id 字符串（HrAudit 口径）");
            assertEquals("7", f.getUpdateBy());
            assertEquals(f.getFollowTime(), f.getCreateTime(), "createTime 与 followTime 同一 now");
            assertEquals("0", f.getDelFlag());
            assertEquals(0, f.getRevision());
            // 不触碰 talent 本体（跟进是子表 INSERT，不走通用 update）
            verify(talentRepository, never()).updateById(any());
        }
    }

    @Test
    void append_talent不存在_拒绝零写入() {
        when(talentRepository.selectById(T1)).thenReturn(null);

        assertEquals(NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.addFollow(T1, cmd("电话沟通"))).getMessage());
        verify(talentFollowRepository, never()).insert(any());
    }

    @Test
    void append_id为null_拒绝零写入() {
        assertEquals("人才 id 不能为空",
                assertThrows(ServiceException.class, () -> service.addFollow(null, cmd("电话沟通"))).getMessage());
        verify(talentFollowRepository, never()).insert(any());
    }

    @Test
    void append_text空白_拒绝零写入() {
        lenient().when(talentRepository.selectById(T1)).thenReturn(talent());

        assertEquals(TEXT_REQUIRED,
                assertThrows(ServiceException.class, () -> service.addFollow(T1, null)).getMessage());
        assertEquals(TEXT_REQUIRED,
                assertThrows(ServiceException.class, () -> service.addFollow(T1, cmd(null))).getMessage());
        assertEquals(TEXT_REQUIRED,
                assertThrows(ServiceException.class, () -> service.addFollow(T1, cmd("   "))).getMessage());
        verify(talentFollowRepository, never()).insert(any());
    }

    @Test
    void append_无登录态_by兜底system_审计兜底system() {
        when(talentRepository.selectById(T1)).thenReturn(talent());

        service.addFollow(T1, cmd("电话沟通"));

        ArgumentCaptor<HrTalentFollow> fc = ArgumentCaptor.forClass(HrTalentFollow.class);
        verify(talentFollowRepository).insert(fc.capture());
        assertEquals("system", fc.getValue().getFollowBy(), "无登录态昵称兜底 system（HrAudit）");
        assertEquals("system", fc.getValue().getCreateBy(), "无登录态审计兜底 system，不得变 \"null\"");
    }
}
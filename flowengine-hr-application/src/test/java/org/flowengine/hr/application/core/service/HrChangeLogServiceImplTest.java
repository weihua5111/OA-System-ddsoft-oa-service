package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.impl.HrChangeLogServiceImpl;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.hr.domain.core.repository.HrChangeLogRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 留痕服务端赋值单测（覆盖清单 #9 operator/IP 防伪造）。
 * 钉住：operator=登录昵称、createBy/updateBy=登录 id 字符串、IP 服务端取（无请求上下文兜底 null）、
 * 时间服务端维护 —— Cmd 无 operator/ip/审计字段可入参；端口只增不改不删（分层杜绝改写）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrChangeLogServiceImplTest {

    private static final String OPERATOR = "9001";
    private static final String NICK = "人事专员";

    @Mock
    private HrChangeLogRepository changeLogRepository;

    @InjectMocks
    private HrChangeLogServiceImpl service;

    private HrChangeLogCmd cmd() {
        HrChangeLogCmd cmd = new HrChangeLogCmd();
        cmd.setEntity(" employee ");
        cmd.setEntityId(777L);
        cmd.setEntityName("张三");
        cmd.setField("phonenumber");
        cmd.setBefore("138*****678");
        cmd.setAfter("139*****999");
        cmd.setSourceDoc("8801");
        return cmd;
    }

    @Test
    void 追加_operator与审计服务端赋值_IP无上下文兜底null() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
            login.when(LoginHelper::getNickName).thenReturn(NICK);
            when(changeLogRepository.append(any(HrChangeLog.class))).thenReturn(31L);

            assertEquals(31L, service.append(cmd()));

            ArgumentCaptor<HrChangeLog> saved = ArgumentCaptor.forClass(HrChangeLog.class);
            verify(changeLogRepository).append(saved.capture());
            assertEquals("employee", saved.getValue().getEntity(), "entity trim 落库");
            assertEquals(777L, saved.getValue().getEntityId());
            assertEquals("phonenumber", saved.getValue().getField());
            assertEquals("138*****678", saved.getValue().getBeforeValue(), "before→beforeValue 列映射");
            assertEquals("139*****999", saved.getValue().getAfterValue());
            assertEquals(NICK, saved.getValue().getOperator(), "operator=登录昵称，非入参");
            assertNull(saved.getValue().getIp(), "无请求上下文 IP 兜底 null，留痕不因此失败");
            assertEquals(OPERATOR, saved.getValue().getCreateBy());
            assertEquals(OPERATOR, saved.getValue().getUpdateBy());
            assertNotNull(saved.getValue().getCreateTime(), "时间服务端维护");
            assertEquals("0", saved.getValue().getDelFlag());
            assertEquals(0, saved.getValue().getRevision());
        }
    }

    @Test
    void Cmd无operator与ip与审计字段_客户端不可伪造() {
        List<String> fields = Arrays.stream(HrChangeLogCmd.class.getDeclaredFields()).map(Field::getName).toList();
        assertFalse(fields.contains("operator"), "operator 不得开放入参");
        assertFalse(fields.contains("ip"), "ip 不得开放入参");
        assertFalse(fields.contains("createBy"));
        assertFalse(fields.contains("createTime"));
        assertFalse(fields.contains("updateBy"));
        assertFalse(fields.contains("updateTime"));
    }

    @Test
    void 端口只增不改不删_分层杜绝留痕改写() {
        List<String> methods = Arrays.stream(HrChangeLogRepository.class.getMethods()).map(Method::getName).toList();
        assertFalse(methods.contains("update"));
        assertFalse(methods.contains("updateById"));
        assertFalse(methods.contains("deleteByIds"));
        assertFalse(methods.contains("remove"));
    }

    @Test
    void 必填校验_空cmd或entity或entityId_拒绝零写入() {
        assertEquals("变更留痕信息不能为空",
                assertThrows(ServiceException.class, () -> service.append(null)).getMessage());

        HrChangeLogCmd noEntity = cmd();
        noEntity.setEntity("  ");
        assertEquals("请填写实体类型",
                assertThrows(ServiceException.class, () -> service.append(noEntity)).getMessage());

        HrChangeLogCmd noId = cmd();
        noId.setEntityId(null);
        assertEquals("请填写实体 id",
                assertThrows(ServiceException.class, () -> service.append(noId)).getMessage());
        verifyNoInteractions(changeLogRepository);
    }
}
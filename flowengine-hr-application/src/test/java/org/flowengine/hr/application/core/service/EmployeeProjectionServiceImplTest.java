package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.cmd.HrEmployeeProfileCmd;
import org.flowengine.hr.application.core.service.impl.EmployeeProjectionServiceImpl;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysUserService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 员工档案写路径单测（覆盖清单 #9 phone/email 写入侧掩码
 * + #10 先读后合并 + T4 调序纪律）。
 * 钉住：phone/email 留痕前后值写入侧掩码（保留首尾 1/3，中间打星，≤2 位原样）；
 * 未变化字段不留痕；cmd 未携带字段保持库中原值（updateUserProfile 整列 SET 防误清）；
 * 留痕先写、转发后执行（防 updateUserProfile 预热缓存幻影）；手机/邮箱唯一前置拒绝。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class EmployeeProjectionServiceImplTest {

    private static final Long USER = 777L;
    private static final String OLD_PHONE = "13812345678";
    private static final String NEW_PHONE = "13900009999";
    private static final String OLD_EMAIL = "zhangsan@example.com";
    private static final String NEW_EMAIL = "lisi@example.com";

    @Mock
    private HrEmployeeProjectionRepository projectionRepository;
    @Mock
    private ISysUserService sysUserService;
    @Mock
    private HrChangeLogService changeLogService;

    @InjectMocks
    private EmployeeProjectionServiceImpl service;

    private SysUserVo exist() {
        SysUserVo vo = new SysUserVo();
        vo.setUserId(USER);
        vo.setNickName("张三");
        vo.setPhonenumber(OLD_PHONE);
        vo.setEmail(OLD_EMAIL);
        vo.setSex("0");
        vo.setStatus("0");
        vo.setAddress("旧地址");
        return vo;
    }

    private void stubExist() {
        lenient().when(sysUserService.selectUserById(USER)).thenReturn(exist());
        lenient().when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(true);
        lenient().when(sysUserService.checkEmailUnique(any(SysUserBo.class))).thenReturn(true);
        lenient().when(sysUserService.updateUserProfile(any(SysUserBo.class))).thenReturn(1);
    }

    @Test
    void 改手机与邮箱_留痕前后值写入侧掩码_未携带字段保持原值() {
        stubExist();
        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        cmd.setPhonenumber(NEW_PHONE);
        cmd.setEmail(NEW_EMAIL);

        service.updateProfile(cmd);

        ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
        verify(changeLogService, times(2)).append(logs.capture());
        HrChangeLogCmd phoneLog = logs.getAllValues().get(0);
        assertEquals("phonenumber", phoneLog.getField());
        assertEquals("138*****678", phoneLog.getBefore(), "11 位手机保留首尾各 3 位");
        assertEquals("139*****999", phoneLog.getAfter());
        assertNotEquals(OLD_PHONE, phoneLog.getBefore(), "明文不得落留痕");
        HrChangeLogCmd emailLog = logs.getAllValues().get(1);
        assertEquals("email", emailLog.getField());
        assertNotEquals(OLD_EMAIL, emailLog.getBefore());
        assertNotEquals(NEW_EMAIL, emailLog.getAfter());
        assertTrue(emailLog.getBefore().startsWith("zhangs") && emailLog.getBefore().endsWith("le.com")
                && emailLog.getBefore().contains("********"), "邮箱保留首尾 1/3：" + emailLog.getBefore());

        // 先读后合并：未携带的 nickName/sex/address 保持库中原值（整列 SET 防误清）
        ArgumentCaptor<SysUserBo> bo = ArgumentCaptor.forClass(SysUserBo.class);
        verify(sysUserService).updateUserProfile(bo.capture());
        assertEquals("张三", bo.getValue().getNickName());
        assertEquals("0", bo.getValue().getSex());
        assertEquals("旧地址", bo.getValue().getAddress());
        assertEquals(NEW_PHONE, bo.getValue().getPhonenumber(), "业务列本身存明文（掩码只作用于留痕）");
        assertEquals(NEW_EMAIL, bo.getValue().getEmail());

        // T4 调序纪律：留痕先写，转发后执行（防缓存幻影）
        InOrder order = inOrder(changeLogService, sysUserService);
        order.verify(changeLogService, times(2)).append(any());
        order.verify(sysUserService).updateUserProfile(any());
    }

    @Test
    void 只改手机_邮箱保持原值且不留痕() {
        stubExist();
        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        cmd.setPhonenumber(NEW_PHONE);

        service.updateProfile(cmd);

        ArgumentCaptor<SysUserBo> bo = ArgumentCaptor.forClass(SysUserBo.class);
        verify(sysUserService).updateUserProfile(bo.capture());
        assertEquals(OLD_EMAIL, bo.getValue().getEmail(), "cmd 未携带邮箱不得清空");
        ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
        verify(changeLogService, times(1)).append(logs.capture());
        assertEquals("phonenumber", logs.getValue().getField());
    }

    @Test
    void 值未变化_零留痕_转发照常() {
        stubExist();
        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        cmd.setPhonenumber(OLD_PHONE);
        cmd.setEmail(OLD_EMAIL);

        service.updateProfile(cmd);

        verifyNoInteractions(changeLogService);
        verify(sysUserService).updateUserProfile(any());
    }

    @Test
    void 短值边界_长度不超过2_掩码原样透传() {
        SysUserVo vo = exist();
        vo.setPhonenumber("13");
        when(sysUserService.selectUserById(USER)).thenReturn(vo);
        when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(true);
        when(sysUserService.checkEmailUnique(any(SysUserBo.class))).thenReturn(true);
        when(sysUserService.updateUserProfile(any(SysUserBo.class))).thenReturn(1);

        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        cmd.setPhonenumber("14");
        service.updateProfile(cmd);

        ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
        verify(changeLogService, times(1)).append(logs.capture());
        assertEquals("13", logs.getValue().getBefore(), "≤2 位无可掩区间，原样");
        assertEquals("14", logs.getValue().getAfter());
    }

    @Test
    void 手机或邮箱重复_前置拒绝零写入() {
        stubExist();
        when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(false);
        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        cmd.setPhonenumber(NEW_PHONE);
        assertEquals("手机号码已存在",
                assertThrows(ServiceException.class, () -> service.updateProfile(cmd)).getMessage());

        when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(true);
        when(sysUserService.checkEmailUnique(any(SysUserBo.class))).thenReturn(false);
        HrEmployeeProfileCmd emailCmd = new HrEmployeeProfileCmd();
        emailCmd.setUserId(USER);
        emailCmd.setEmail(NEW_EMAIL);
        assertEquals("邮箱已存在",
                assertThrows(ServiceException.class, () -> service.updateProfile(emailCmd)).getMessage());

        verify(sysUserService, never()).updateUserProfile(any());
        verifyNoInteractions(changeLogService);
    }

    @Test
    void 性别非法或员工不存在_拒绝() {
        HrEmployeeProfileCmd badSex = new HrEmployeeProfileCmd();
        badSex.setUserId(USER);
        badSex.setSex("9");
        assertEquals("性别非法，应为 0/1/2",
                assertThrows(ServiceException.class, () -> service.updateProfile(badSex)).getMessage());

        when(sysUserService.selectUserById(USER)).thenReturn(null);
        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        assertEquals("员工不存在或已删除",
                assertThrows(ServiceException.class, () -> service.updateProfile(cmd)).getMessage());
        verify(sysUserService, never()).updateUserProfile(any());
    }

    @Test
    void 转发更新0行_中文拒绝() {
        stubExist();
        when(sysUserService.updateUserProfile(any(SysUserBo.class))).thenReturn(0);
        HrEmployeeProfileCmd cmd = new HrEmployeeProfileCmd();
        cmd.setUserId(USER);
        cmd.setNickName("张三丰");
        assertEquals("员工资料更新失败，请刷新后重试",
                assertThrows(ServiceException.class, () -> service.updateProfile(cmd)).getMessage());
    }

    @Test
    void 状态切换_幂等不写不留痕_非法值拒绝_成功留痕() {
        stubExist();
        // 幂等：当前已是 0
        service.updateStatus(USER, "0");
        verify(sysUserService, never()).updateUserStatus(anyLong(), anyString());
        verifyNoInteractions(changeLogService);

        assertEquals("账号状态非法，应为 0（正常）或 1（停用）",
                assertThrows(ServiceException.class, () -> service.updateStatus(USER, "9")).getMessage());

        when(sysUserService.updateUserStatus(USER, "1")).thenReturn(1);
        service.updateStatus(USER, "1");
        verify(sysUserService).updateUserStatus(USER, "1");
        ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
        verify(changeLogService, times(1)).append(logs.capture());
        assertEquals("status", logs.getValue().getField());
        assertEquals("0", logs.getValue().getBefore());
        assertEquals("1", logs.getValue().getAfter());
    }

    @Test
    void 档案详情_主岗位外的兼岗填充_按主岗id排除而非最小id() {
        org.flowengine.hr.domain.core.projection.HrEmployeeView view =
                new org.flowengine.hr.domain.core.projection.HrEmployeeView();
        view.setUserId(USER);
        // R1 主岗裁决：主岗=COALESCE(extension.primary_post_id, min(post_id))，此处主岗 305 非最小 id
        view.setPostId(305L);
        when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(view);
        when(projectionRepository.selectPostIdsByUserId(USER)).thenReturn(List.of(300L, 305L, 306L));

        assertEquals(List.of(300L, 306L), service.detail(USER).getOtherPostIds(),
                "兼岗=全部岗位−主岗 id（主岗不必是最小 post_id，subList(1..) 口径已废）");
    }

    @Test
    void 档案详情_存量无主岗标记_回退最小id口径不变() {
        org.flowengine.hr.domain.core.projection.HrEmployeeView view =
                new org.flowengine.hr.domain.core.projection.HrEmployeeView();
        view.setUserId(USER);
        view.setPostId(300L); // 投影 COALESCE 回退 min(post_id)
        when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(view);
        when(projectionRepository.selectPostIdsByUserId(USER)).thenReturn(List.of(300L, 305L, 306L));

        assertEquals(List.of(305L, 306L), service.detail(USER).getOtherPostIds(),
                "存量用户主岗=min(post_id)，兼容口径与修复前一致");
    }
}
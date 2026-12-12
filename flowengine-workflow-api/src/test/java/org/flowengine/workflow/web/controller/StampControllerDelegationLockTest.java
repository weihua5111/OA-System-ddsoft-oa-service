package org.flowengine.workflow.web.controller;

import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.StampApplicationService;
import org.flowengine.workflow.application.workflow.vo.StampVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * StampController 委托行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：类型过滤、不存在/重名失败文案、创建请求字段透传、
 * 删除异常转失败响应——移除从未被读写的死注入 IOssUploadService 后断言一字不改复验。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StampController 委托与文案")
@Tag("dev")
class StampControllerDelegationLockTest {

    @Mock
    private StampApplicationService stampApplicationService;

    @InjectMocks
    private StampController controller;

    private static StampVO stamp(Long id, String type) {
        StampVO vo = new StampVO();
        vo.setId(id);
        vo.setUserId(77L);
        vo.setStampType(type);
        return vo;
    }

    @Test
    @DisplayName("getStampList 按 stampType 过滤，未传类型返回全量")
    void 列表类型过滤() {
        when(stampApplicationService.getUserStamps(77L))
                .thenReturn(List.of(stamp(1L, "official"), stamp(2L, "personal")));
        assertThat(controller.getStampList(77L, "personal").getData()).hasSize(1);
        assertThat(controller.getStampList(77L, null).getData()).hasSize(2);
        assertThat(controller.getStampList(77L, "").getData()).hasSize(2);
    }

    @Test
    @DisplayName("getStampDetail 不存在时失败文案「印章不存在」")
    void 详情不存在文案() {
        when(stampApplicationService.getStampById(9L)).thenReturn(null);
        R<StampVO> r = controller.getStampDetail(9L);
        assertThat(r.getCode()).isEqualTo(500);
        assertThat(r.getMsg()).isEqualTo("印章不存在");
    }

    @Test
    @DisplayName("createStamp 重名时失败文案「印章名称已存在」且不落库")
    void 创建重名文案() {
        StampController.StampCreateRequest req = new StampController.StampCreateRequest();
        req.setUserId(77L);
        req.setStampName("公章");
        when(stampApplicationService.checkStampNameExists(77L, "公章", null)).thenReturn(true);
        R<Long> r = controller.createStamp(req);
        assertThat(r.getMsg()).isEqualTo("印章名称已存在");
        verify(stampApplicationService, org.mockito.Mockito.never()).createStamp(any());
    }

    @Test
    @DisplayName("createStamp 请求字段逐一透传到应用层构建器")
    void 创建字段透传() {
        StampController.StampCreateRequest req = new StampController.StampCreateRequest();
        req.setUserId(77L);
        req.setStampName("公章");
        req.setStampPath("stamps/a.png");
        req.setStampType("official");
        req.setIsDefault(true);
        req.setWidth(100);
        req.setHeight(60);
        when(stampApplicationService.checkStampNameExists(77L, "公章", null)).thenReturn(false);
        when(stampApplicationService.createStamp(any())).thenReturn(5L);

        assertThat(controller.createStamp(req).getData()).isEqualTo(5L);
        ArgumentCaptor<StampApplicationService.StampCreateRequest> captor =
                ArgumentCaptor.forClass(StampApplicationService.StampCreateRequest.class);
        verify(stampApplicationService).createStamp(captor.capture());
        StampApplicationService.StampCreateRequest sent = captor.getValue();
        assertThat(sent.getUserId()).isEqualTo(77L);
        assertThat(sent.getStampName()).isEqualTo("公章");
        assertThat(sent.getStampPath()).isEqualTo("stamps/a.png");
        assertThat(sent.getStampType()).isEqualTo("official");
        assertThat(sent.getIsDefault()).isTrue();
        assertThat(sent.getWidth()).isEqualTo(100);
        assertThat(sent.getHeight()).isEqualTo(60);
    }

    @Test
    @DisplayName("deleteStamp 运行异常转失败响应原文，setDefaultStamp 成功返回 success")
    void 删除异常与默认成功() {
        org.mockito.Mockito.doThrow(new IllegalStateException("印章正在使用"))
                .when(stampApplicationService).deleteStamp(1L, 77L);
        assertThat(controller.deleteStamp(1L, 77L).getMsg()).isEqualTo("印章正在使用");

        R<Void> r = controller.setDefaultStamp(1L, 77L);
        assertThat(r.getCode()).isEqualTo(200);
        assertThat(r.getMsg()).isEqualTo("success");
        verify(stampApplicationService).setDefaultStamp(1L, 77L);
    }
}
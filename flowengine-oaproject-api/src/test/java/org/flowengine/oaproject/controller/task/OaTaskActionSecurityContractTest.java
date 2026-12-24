package org.flowengine.oaproject.controller.task;

import static org.flowengine.oaproject.controller.task.ControllerContractSupport.method;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestMapping;

/** 任务 Action Mesh 入口的越权防线契约：传统 HTTP 权限注解不可缺失。 */
@Tag("dev")
class OaTaskActionSecurityContractTest {

    @Test
    void taskActionEndpoints_shouldKeepRequiredSaCheckPermission() {
        assertArrayEquals(new String[]{"/oa/task"},
                OaTaskController.class.getAnnotation(RequestMapping.class).value());

        SaCheckPermission create = method(OaTaskController.class, "createTask")
                .getAnnotation(SaCheckPermission.class);
        SaCheckPermission assign = method(OaTaskController.class, "assignExecutor")
                .getAnnotation(SaCheckPermission.class);
        SaCheckPermission finish = method(OaTaskController.class, "finishTask")
                .getAnnotation(SaCheckPermission.class);

        assertNotNull(create);
        assertNotNull(assign);
        assertNotNull(finish);
        assertArrayEquals(new String[]{"task:task:add"}, create.value());
        assertArrayEquals(new String[]{"task:task:assign"}, assign.value());
        assertArrayEquals(new String[]{"task:task:finish"}, finish.value());
    }
}
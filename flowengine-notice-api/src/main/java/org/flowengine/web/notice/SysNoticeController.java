package org.flowengine.web.notice;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.notice.application.SysNoticeApplicationService;
import org.flowengine.notice.domain.model.entity.SysNoticeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 站内信/消息通知 REST
 * 路径对齐oa-jees…系统/admin/oanotice，支持/oa/api/admin/oanotice
 */
@RestController("flowengineNoticeController")
@RequestMapping({"/admin/oanotice", "/oa/api/admin/oanotice"})
@SaCheckLogin
public class SysNoticeController {

    private static final Logger log = LoggerFactory.getLogger(SysNoticeController.class);

    private final SysNoticeApplicationService noticeService;

    public SysNoticeController(SysNoticeApplicationService noticeService) {
        this.noticeService = noticeService;
    }

    // ==================== 模块管理 ====================

    // R2-F-23：全局通知模块注册表写操作无已注册权限点（notice:module:manage 未注册），按规范用管理员内联守卫
    @PostMapping("/addModule")
    public R<Void> addModule(@RequestBody ModuleRequest req) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护通知模块");
            }
            SysNoticeModule m = new SysNoticeModule();
            m.setCode(req.getCode());
            m.setName(req.getName());
            m.setType(req.getType());
            m.setSortNo(req.getSort());
            m.setStatus(req.getStatus());
            m.setPackupMode(req.getPackupMode());
            m.setDisplayMode(req.getDisplayMode());
            m.setRing(req.getRing());
            m.setOptionType(req.getOptionType());
            noticeService.addModule(m, LoginHelper.getUserIdStr());
            return R.ok();
        } catch (IllegalStateException e) {
            log.error("[SysNotice] 新增模块失败(业务异常): {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (ServiceException e) {
            log.error("[SysNotice] 新增模块失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 新增模块失败(系统异常)", e);
            return R.fail("新增失败: " + e.getMessage());
        }
    }

    @PostMapping("/delModule")
    public R<Void> delModule(@RequestBody ModuleRequest req) {
        try {
            // R2-F-23：全局通知模块删除无已注册权限点，按规范用管理员内联守卫
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护通知模块");
            }
            if (req.getId() == null || req.getId().isBlank()) {
                return R.fail("id不能为空");
            }
            noticeService.delModule(req.getId());
            return R.ok();
        } catch (ServiceException e) {
            log.error("[SysNotice] 删除模块失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("删除失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 删除模块失败(系统异常)", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    @PostMapping("/findModuleList")
    public R<List<SysNoticeModule>> findModuleList(@RequestBody ModuleRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            return R.ok(noticeService.findModuleList(req.getOptionType()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询模块列表失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询模块列表失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 用户选项 ====================

    @PostMapping("/initUserNoticeOption")
    public R<Void> initUserNoticeOption(@RequestBody List<ModuleRequest> list) {
        try {
            String uid = LoginHelper.getUserIdStr();
            for (ModuleRequest req : list) {
                if (req.getOptionType() != null) {
                    noticeService.initUserNoticeOption(uid, req.getOptionType(), uid);
                    break;
                }
            }
            return R.ok();
        } catch (ServiceException e) {
            log.error("[SysNotice] 初始化用户选项失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("初始化失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 初始化用户选项失败(系统异常)", e);
            return R.fail("初始化失败：" + e.getMessage());
        }
    }

    @PostMapping("/findOptionsList")
    public R<List<SysNoticeModule>> findOptionsList(@RequestBody ModuleRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findOptionsList(uid, req.getOptionType()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询用户选项失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询用户选项失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 消息查询 ====================

    @PostMapping("/readNotice")
    public R<Void> readNotice(@RequestParam String id) {
        try {
            noticeService.readNotice(Long.parseLong(id));
            return R.ok();
        } catch (NumberFormatException e) {
            log.error("[SysNotice] 标记已读失败(参数格式错误): id={}", id, e);
            return R.fail("ID格式错误: " + id);
        } catch (ServiceException e) {
            log.error("[SysNotice] 标记已读失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("操作失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 标记已读失败(系统异常)", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 标记已读（GET 版本，供 Electron 客户端调用）
     * 与 POST /readNotice 同逻辑；ids 逗号分隔可批量，05 契约 §10
     */
    @GetMapping("/readNotice")
    public R<Void> readNoticeGet(@RequestParam(required = false) Long id,
                                 @RequestParam(required = false) String ids) {
        try {
            if (id != null) {
                noticeService.readNotice(id);
                return R.ok();
            }
            if (ids != null && !ids.isBlank()) {
                for (String part : ids.split(",")) {
                    if (part.isBlank()) {
                        continue;
                    }
                    noticeService.readNotice(Long.parseLong(part.trim()));
                }
                return R.ok();
            }
            return R.fail("id或ids不能为空");
        } catch (NumberFormatException e) {
            log.error("[SysNotice] GET标记已读失败(参数格式错误): id={}, ids={}", id, ids, e);
            return R.fail("ID格式错误");
        } catch (ServiceException e) {
            log.error("[SysNotice] GET标记已读失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("操作失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] GET标记已读失败(系统异常)", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 全部标记已读
     */
    @PostMapping("/markAllAsRead")
    public R<Void> markAllAsRead() {
        try {
            String uid = LoginHelper.getUserIdStr();
            noticeService.markAllAsRead(uid);
            return R.ok();
        } catch (ServiceException e) {
            log.error("[SysNotice] 全部已读失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("操作失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 全部已读失败(系统异常)", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 全部标记已读（GET 版本，供 Electron 客户端调用）
     * 与 POST /markAllAsRead 同逻辑；code 为模块编码占位参数，当前标记全模块已读
     */
    @GetMapping("/readAllNotice")
    public R<Void> readAllNoticeGet(@RequestParam(required = false) String code) {
        try {
            String uid = LoginHelper.getUserIdStr();
            noticeService.markAllAsRead(uid);
            return R.ok();
        } catch (ServiceException e) {
            log.error("[SysNotice] GET全部已读失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("操作失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] GET全部已读失败(系统异常)", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/findSystemNoticeList")
    public R<List<Map<String, Object>>> findSystemNoticeList(@RequestBody NoticeRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findSystemNoticeList(uid, req.getOptionType()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询系统消息失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询系统消息失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/findNoticeList")
    public R<List<Map<String, Object>>> findNoticeList(@RequestBody NoticeRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findNoticeList(
                    uid, uid, req.getModuleCode(), req.getFunctionCode(),
                    req.getReadFlag(), req.getContent(), req.getOptionType()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询消息列表失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询消息列表失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/findTotalNoticeList")
    public R<List<Map<String, Object>>> findTotalNoticeList(@RequestBody NoticeRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findTotalNoticeList(uid, req.getOptionType()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询首页消息失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询首页消息失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/findUnreadCountList")
    public R<List<Map<String, Object>>> findUnreadCountList(@RequestBody NoticeRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findUnreadCountList(uid, req.getOptionType()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询未读数失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询未读数失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/findPcTotalNoticeList")
    public R<Map<String, Object>> findPcTotalNoticeList(@RequestBody NoticeRequest req) {
        try {
            if (req.getOptionType() == null || req.getOptionType().isBlank()) {
                return R.fail("optionType不能为空");
            }
            String uid = LoginHelper.getUserIdStr();
            // 透传 moduleCode/functionCode/content/pageNo/pageSize（此前被丢弃，
            // 导致通知页各 tab 过滤与分页失效）；返回 {data: 当前页, totalCount: 总数}
            return R.ok(noticeService.findPcTotalNoticeList(uid, req.getOptionType(), req.getReadFlag(),
                    req.getModuleCode(), req.getFunctionCode(), req.getContent(), req.getPageNo(), req.getPageSize()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询PC消息失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询PC消息失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/findUnReadTotal")
    public R<Map<String, Object>> findUnReadTotal() {
        try {
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findUnReadTotal(uid));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询总未读数失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询总未读数失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/findUnReadCount")
    public R<Integer> findUnReadCount() {
        try {
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findUnReadCount(uid));
        } catch (ServiceException e) {
            log.error("[SysNotice] 查询总未读数失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 查询总未读数失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/findNoticeAssemblyList")
    public R<List<Map<String, Object>>> findNoticeAssemblyList(@RequestBody NoticeRequest req) {
        try {
            String uid = LoginHelper.getUserIdStr();
            return R.ok(noticeService.findNoticeAssemblyList(
                    uid, uid, req.getModuleCode(), req.getFunctionCode(),
                    req.getReadFlag(), req.getContent()));
        } catch (ServiceException e) {
            log.error("[SysNotice] 组合查询消息失败(服务异常): code={}, msg={}", e.getCode(), e.getMessage());
            return R.fail("查询失败: " + e.getMessage());
        } catch (Exception e) {
            log.error("[SysNotice] 组合查询消息失败(系统异常)", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== DTO ====================

    public static class ModuleRequest {
        private String id;
        private String code;
        private String name;
        private String type;
        private Integer sort;
        private String status;
        private String packupMode;
        private String displayMode;
        private String ring;
        private String optionType;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public Integer getSort() {
            return sort;
        }

        public void setSort(Integer sort) {
            this.sort = sort;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getPackupMode() {
            return packupMode;
        }

        public void setPackupMode(String packupMode) {
            this.packupMode = packupMode;
        }

        public String getDisplayMode() {
            return displayMode;
        }

        public void setDisplayMode(String displayMode) {
            this.displayMode = displayMode;
        }

        public String getRing() {
            return ring;
        }

        public void setRing(String ring) {
            this.ring = ring;
        }

        public String getOptionType() {
            return optionType;
        }

        public void setOptionType(String optionType) {
            this.optionType = optionType;
        }
    }

    public static class NoticeRequest {
        private String moduleCode;
        private String functionCode;
        private String readFlag;
        private String content;
        private String optionType;
        private Integer pageNo;
        private Integer pageSize;

        public String getModuleCode() {
            return moduleCode;
        }

        public void setModuleCode(String moduleCode) {
            this.moduleCode = moduleCode;
        }

        public String getFunctionCode() {
            return functionCode;
        }

        public void setFunctionCode(String functionCode) {
            this.functionCode = functionCode;
        }

        public String getReadFlag() {
            return readFlag;
        }

        public void setReadFlag(String readFlag) {
            this.readFlag = readFlag;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getOptionType() {
            return optionType;
        }

        public void setOptionType(String optionType) {
            this.optionType = optionType;
        }

        public Integer getPageNo() {
            return pageNo;
        }

        public void setPageNo(Integer pageNo) {
            this.pageNo = pageNo;
        }

        public Integer getPageSize() {
            return pageSize;
        }

        public void setPageSize(Integer pageSize) {
            this.pageSize = pageSize;
        }
    }
}
